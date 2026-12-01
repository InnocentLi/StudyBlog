package BackEnd.Java.JavaBasic.src;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * 静态代理和 JDK 动态代理示例。
 */
class ProxyDemo {

    public static void main(String[] args) {
        demonstrateStaticProxy();
        demonstrateJdkDynamicProxy();
    }

    private static void demonstrateStaticProxy() {
        System.out.println("=== 静态代理 ===");
        SmsService proxy = new SmsProxy(new SmsServiceImpl());
        proxy.send("java");
    }

    private static void demonstrateJdkDynamicProxy() {
        System.out.println("\n=== JDK 动态代理 ===");
        SmsService target = new SmsServiceImpl();
        SmsService proxy = (SmsService) Proxy.newProxyInstance(
                target.getClass().getClassLoader(),
                target.getClass().getInterfaces(),
                new DebugInvocationHandler(target));
        proxy.send("java");
    }

    private interface SmsService {
        String send(String message);
    }

    private static class SmsServiceImpl implements SmsService {
        @Override
        public String send(String message) {
            System.out.println("send message:" + message);
            return message;
        }
    }

    private static class SmsProxy implements SmsService {
        private final SmsService target;

        private SmsProxy(SmsService target) {
            this.target = target;
        }

        @Override
        public String send(String message) {
            System.out.println("before method send()");
            String result = target.send(message);
            System.out.println("after method send()");
            return result;
        }
    }

    private static class DebugInvocationHandler implements InvocationHandler {
        private final Object target;

        private DebugInvocationHandler(Object target) {
            this.target = target;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            System.out.println("before method " + method.getName());
            try {
                Object result = method.invoke(target, args);
                System.out.println("after method " + method.getName());
                return result;
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }
}
