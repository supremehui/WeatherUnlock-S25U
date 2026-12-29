package com.weatherunlock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Lightweight zero-dependency DEX string-reference scanner.
 * Finds which obfuscated classes in a target APK reference specific constant strings
 * (e.g. "content://com.samsung.android.aicore.feature", "visionlvm", "CurrentWeatherData",
 * "createWeatherEffect, weatherEffect="), enabling automatic adaptation across
 * One UI 7 / 8 / 8.5 / 9 and S23 / S24 / S25 / S26 without hardcoding R8 names.
 */
public final class DexFeatureFinder {

    private DexFeatureFinder() {}

    /**
     * Scans all classes*.dex inside apkPath for classes whose method bytecode contains
     * const-string / const-string/jumbo references to any of the requested target strings.
     *
     * @return map from targetString -> list of Java class names (dot-separated, e.g. "M8.a")
     */
    public static Map<String, List<String>> findClassesByStrings(String apkPath, String... targetStrings) {
        Map<String, List<String>> results = new HashMap<>();
        for (String s : targetStrings) {
            results.put(s, new ArrayList<String>());
        }
        if (apkPath == null || targetStrings.length == 0) {
            return results;
        }
        Set<String> wantedSet = new HashSet<>();
        for (String s : targetStrings) {
            wantedSet.add(s);
        }

        try (ZipFile zip = new ZipFile(apkPath)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.startsWith("classes") || !name.endsWith(".dex") || name.contains("/")) {
                    continue;
                }
                byte[] dex = readEntry(zip, entry);
                if (dex != null && dex.length > 112) {
                    scanDex(dex, wantedSet, results);
                }
            }
        } catch (Throwable ignored) {
        }
        return results;
    }

    private static byte[] readEntry(ZipFile zip, ZipEntry entry) {
        try (InputStream is = zip.getInputStream(entry)) {
            int size = (int) entry.getSize();
            ByteArrayOutputStream bos = new ByteArrayOutputStream(size > 0 ? size : 65536);
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void scanDex(byte[] dex, Set<String> wantedStrings, Map<String, List<String>> results) {
        ByteBuffer bb = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN);
        // Verify DEX magic "dex\n"
        if (dex[0] != 'd' || dex[1] != 'e' || dex[2] != 'x' || dex[3] != '\n') {
            return;
        }

        int stringIdsSize = bb.getInt(56);
        int stringIdsOff = bb.getInt(60);
        int typeIdsSize = bb.getInt(64);
        int typeIdsOff = bb.getInt(68);
        int classDefsSize = bb.getInt(96);
        int classDefsOff = bb.getInt(100);

        // 1. Find indices of wanted strings in this DEX (fast skip if none present!)
        Map<Integer, String> idxToWanted = new HashMap<>();
        for (int i = 0; i < stringIdsSize; i++) {
            int strDataOff = bb.getInt(stringIdsOff + i * 4);
            String s = readMutf8String(dex, strDataOff);
            if (s != null && wantedStrings.contains(s)) {
                idxToWanted.put(i, s);
                if (idxToWanted.size() == wantedStrings.size()) {
                    break;
                }
            }
        }
        if (idxToWanted.isEmpty()) {
            return;
        }

        // Fast lookup flags
        int minIdx = Integer.MAX_VALUE;
        int maxIdx = -1;
        for (int idx : idxToWanted.keySet()) {
            if (idx < minIdx) minIdx = idx;
            if (idx > maxIdx) maxIdx = idx;
        }

        // 2. Walk class_defs and inspect each class's method code_items for const-string opcodes
        for (int c = 0; c < classDefsSize; c++) {
            int defOff = classDefsOff + c * 32;
            int classIdx = bb.getInt(defOff);
            int classDataOff = bb.getInt(defOff + 24);
            if (classDataOff <= 0 || classDataOff >= dex.length) {
                continue;
            }

            Set<String> matchedForClass = scanClassDataForStrings(dex, bb, classDataOff, idxToWanted, minIdx, maxIdx);
            if (matchedForClass != null && !matchedForClass.isEmpty()) {
                if (classIdx >= 0 && classIdx < typeIdsSize) {
                    int descStrIdx = bb.getInt(typeIdsOff + classIdx * 4);
                    int descDataOff = bb.getInt(stringIdsOff + descStrIdx * 4);
                    String desc = readMutf8String(dex, descDataOff);
                    if (desc != null && desc.startsWith("L") && desc.endsWith(";")) {
                        String javaName = desc.substring(1, desc.length() - 1).replace('/', '.');
                        for (String hit : matchedForClass) {
                            List<String> list = results.get(hit);
                            if (list != null && !list.contains(javaName)) {
                                list.add(javaName);
                            }
                        }
                    }
                }
            }
        }
    }

    private static Set<String> scanClassDataForStrings(
            byte[] dex, ByteBuffer bb, int off,
            Map<Integer, String> idxToWanted, int minIdx, int maxIdx
    ) {
        int[] p = new int[]{off};
        int staticFieldsSize = readUleb128(dex, p);
        int instanceFieldsSize = readUleb128(dex, p);
        int directMethodsSize = readUleb128(dex, p);
        int virtualMethodsSize = readUleb128(dex, p);

        // Skip fields (2 uleb128 each)
        int fieldSkip = (staticFieldsSize + instanceFieldsSize) * 2;
        for (int i = 0; i < fieldSkip; i++) {
            readUleb128(dex, p);
        }

        Set<String> hits = null;
        int totalMethods = directMethodsSize + virtualMethodsSize;
        for (int i = 0; i < totalMethods; i++) {
            readUleb128(dex, p); // method_idx_diff
            readUleb128(dex, p); // access_flags
            int codeOff = readUleb128(dex, p);
            if (codeOff <= 0 || codeOff + 16 >= dex.length) {
                continue;
            }
            int insnsSize = bb.getInt(codeOff + 12);
            int insnsStart = codeOff + 16;
            int insnsEnd = insnsStart + insnsSize * 2;
            if (insnsSize <= 0 || insnsEnd > dex.length) {
                continue;
            }
            for (int pos = insnsStart; pos + 2 < insnsEnd; pos += 2) {
                int opcode = dex[pos] & 0xFF;
                if (opcode == 0x1a) { // const-string vAA, string@BBBB (2 code units)
                    int strIdx = (dex[pos + 2] & 0xFF) | ((dex[pos + 3] & 0xFF) << 8);
                    if (strIdx >= minIdx && strIdx <= maxIdx) {
                        String hit = idxToWanted.get(strIdx);
                        if (hit != null) {
                            if (hits == null) hits = new HashSet<>();
                            hits.add(hit);
                        }
                    }
                } else if (opcode == 0x1b && pos + 4 < insnsEnd) { // const-string/jumbo (3 code units)
                    int strIdx = bb.getInt(pos + 2);
                    if (strIdx >= minIdx && strIdx <= maxIdx) {
                        String hit = idxToWanted.get(strIdx);
                        if (hit != null) {
                            if (hits == null) hits = new HashSet<>();
                            hits.add(hit);
                        }
                    }
                }
            }
        }
        return hits;
    }

    private static int readUleb128(byte[] data, int[] posRef) {
        int result = 0;
        int shift = 0;
        int p = posRef[0];
        while (p < data.length) {
            int b = data[p++] & 0xFF;
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) break;
            shift += 7;
        }
        posRef[0] = p;
        return result;
    }

    private static String readMutf8String(byte[] data, int off) {
        if (off < 0 || off >= data.length) return null;
        int[] p = new int[]{off};
        readUleb128(data, p); // utf16_size
        int start = p[0];
        int end = start;
        while (end < data.length && data[end] != 0) {
            end++;
        }
        if (end <= start) return "";
        return new String(data, start, end - start, StandardCharsets.UTF_8);
    }
}
