package de.robv.android.xposed.callbacks;

/** Compile-time stub only. The real class is provided by LSPosed at runtime. */
public final class XC_LoadPackage {

    private XC_LoadPackage() {
    }

    public static final class LoadPackageParam {
        public String packageName;
        public ClassLoader classLoader;
        public String processName;
        public android.content.pm.ApplicationInfo appInfo;
        public boolean isFirstApplication;
    }
}
