package BackEnd.Java.JavaBasic.src;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;


/**
 * 反射示例类。
 *
 * <p>演示 JDK 动态代理、注解注入、类加载、反射操作和泛型类型信息。</p>
 *
 * <p>通过反射可以动态操作类的字段、方法和构造函数。</p>
 *
 * <p>Spring 框架也大量使用反射实现依赖注入、AOP 等功能。</p>
 */
class ReflectionDemo {

    public static void main(String[] args) throws Exception {
        demonstrateDynamicProxy();
        demonstrateAnnotationInjection();
        demonstrateClassLoading();
        demonstrateReflectionOperations();
        demonstrateGenericTypeInformation();
    }

    private static void demonstrateDynamicProxy() {
        // 创建 JDK 动态代理实例
        System.out.println("=== JDK 动态代理 ===");
        SmsService target = new SmsServiceImpl();
        SmsService proxy = (SmsService) Proxy.newProxyInstance(
                target.getClass().getClassLoader(),
                target.getClass().getInterfaces(),
                new DebugInvocationHandler(target));
        proxy.send("java");
    }

    private static void demonstrateAnnotationInjection() throws IllegalAccessException {
        System.out.println("\n=== 运行时注解与字段注入 ===");
        Properties properties = new Properties();
        properties.setProperty("app.name", "StudyBlog");
        // 模拟配置文件注入
        // AppConfig 对象注入配置属性 
        // 通过反射将 Properties 中的值注入到 AppConfig 对象的字段中
        AppConfig config = new AppConfig();
        ValueInjector.inject(config, properties);
        System.out.println(config.getAppName());
    }

    private static void demonstrateClassLoading() throws ClassNotFoundException {
        System.out.println("\n=== 获取 Class 对象 ===");
        Class<?> fromClassLiteral = Init.class;
        ClassLoader loader = ReflectionDemo.class.getClassLoader();
        Class<?> fromLoadClass = loader.loadClass(Init.class.getName());
        Class<?> withoutInitialization =
                Class.forName(Init.class.getName(), false, loader);
        Class<?> withInitialization = Class.forName(Init.class.getName());
        // 输出不同方式获取的 Class 对象是否相同
        System.out.println("不同方式获取的是同一个 Class 对象："
                + (fromClassLiteral == fromLoadClass
                && fromLoadClass == withoutInitialization
                && withoutInitialization == withInitialization));
    }

    private static void demonstrateReflectionOperations() throws ReflectiveOperationException {
        System.out.println("\n=== 反射创建对象、调用方法和读写字段 ===");
        Class<TargetObject> targetClass = TargetObject.class;
        TargetObject target = targetClass.getDeclaredConstructor().newInstance();

        for (Method method : targetClass.getDeclaredMethods()) {
            System.out.println("方法：" + method.getName());
        }

        Method publicMethod = targetClass.getDeclaredMethod("publicMethod", String.class);
        publicMethod.invoke(target, "StudyBlog");

        Field valueField = targetClass.getDeclaredField("value");
        valueField.setAccessible(true);
        System.out.println("修改前：" + valueField.get(target));
        valueField.set(target, "Reflection");

        Method privateMethod = targetClass.getDeclaredMethod("privateMethod");
        privateMethod.setAccessible(true);
        privateMethod.invoke(target);

        Method add = MoreDemo.class.getMethod("add", int.class, int.class);
        System.out.println("静态方法结果：" + add.invoke(null, 1, 2));
        System.out.println("静态修饰符：" + Modifier.isStatic(add.getModifiers()));

        int[] values = (int[]) Array.newInstance(int.class, 3);
        Array.set(values, 0, 10);
        System.out.println("反射创建的数组首项：" + values[0]);

        try {
            MoreDemo.class.getMethod("fail").invoke(null);
        } catch (InvocationTargetException e) {
            System.out.println("目标方法异常：" + e.getCause());
        }
    }

    private static void demonstrateGenericTypeInformation() throws NoSuchFieldException {
        System.out.println("\n=== 读取字段泛型信息 ===");
        Field names = MoreDemo.class.getDeclaredField("names");
        ParameterizedType type = (ParameterizedType) names.getGenericType();
        System.out.println("names 的元素类型：" + type.getActualTypeArguments()[0]);

        System.out.println("\n=== 反射绕过泛型检查 ===");
        List<Integer> numbers = new ArrayList<>();
        numbers.add(1);
        try {
            Method add = numbers.getClass().getMethod("add", Object.class);
            add.invoke(numbers, "a");
            System.out.println("列表内容：" + numbers);
            Integer value = numbers.get(1);
            System.out.println(value);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("反射添加元素失败", e.getCause());
        } catch (ClassCastException e) {
            System.out.println("读取时发生类型转换异常：" + e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("反射调用失败", e);
        }
    }

    public interface SmsService {
        String send(String message);
    }

    private static class SmsServiceImpl implements SmsService {
        @Override
        public String send(String message) {
            System.out.println("send message: " + message);
            return message;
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

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    private @interface MyValue {
        String value();
    }

    private static class AppConfig {
        @MyValue("app.name")
        private String appName;

        private String getAppName() {
            return appName;
        }
    }

    private static class ValueInjector {
        private static void inject(Object bean, Properties properties)
                throws IllegalAccessException {
            for (Field field : bean.getClass().getDeclaredFields()) {
                MyValue annotation = field.getAnnotation(MyValue.class);
                if (annotation != null) {
                    field.setAccessible(true);
                    field.set(bean, properties.getProperty(annotation.value()));
                }
            }
        }
    }

    private static class Init {
        static {
            System.out.println("Init 静态代码块执行");
        }
    }

    private static class TargetObject {
        private String value = "StudyBlog";

        // 公共方法示例 你可能在vscode看到The method publicMethod(String) from the type ReflectionDemo.TargetObject is never used locallyJava(603979894)
        // 这是因为该方法可能通过反射调用，而不是直接在代码中调用
        // 家了这个就没有报未使用警告@SuppressWarnings("unused")
        @SuppressWarnings("unused")
        public void publicMethod(String message) {
            System.out.println("I love " + message);
        }
        // 这个没有加就会有警告提示，因为 private 方法未被直接调用，可能会被反射调用
        private void privateMethod() {
            System.out.println("value is " + value);
        }
    }

    private static class MoreDemo {
        private List<String> names;

        public static int add(int a, int b) {
            return a + b;
        }

        public static void fail() {
            throw new IllegalStateException("boom");
        }
    }
}
