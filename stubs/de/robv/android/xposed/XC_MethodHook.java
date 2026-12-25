package de.robv.android.xposed;

/** Compile-time stub only. The real class is provided by LSPosed at runtime. */
public abstract class XC_MethodHook {

    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
    }

    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
    }

    public static final class MethodHookParam {
        public Object thisObject;
        public java.lang.reflect.Member method;
        public Object[] args;
        private Object result;

        public Object getResult() {
            return result;
        }

        public void setResult(Object result) {
            this.result = result;
        }

        public Throwable getThrowable() {
            return null;
        }

        public void setThrowable(Throwable throwable) {
        }

        public boolean hasThrowable() {
            return false;
        }
    }

    public static class Unhook {
        public void unhook() {
        }
    }
}
