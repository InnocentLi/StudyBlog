// package BackEnd.Java.JavaBasic.src;
// // import net.sf.cglib.proxy.Enhancer;
// // import net.sf.cglib.proxy.MethodInterceptor;
// // import net.sf.cglib.proxy.MethodProxy;

// import java.lang.reflect.Method;
// import net.sf.cglib.proxy.Enhancer;
// import net.sf.cglib.proxy.MethodInterceptor;
// import net.sf.cglib.proxy.MethodProxy;

// /**
//  * CGLIB 动态代理示例。
//  *
//  * <p>运行前需添加 cglib 依赖；原版 cglib 在 JDK 17+ 还需要按文档说明开放 java.lang。</p>
//  */
// // 这个类演示了如何使用 CGLIB 创建动态代理。
// // docker run --rm --mount "type=bind,source=.\BackEnd\Java\JavaBasic,target=/workspace" -w /workspace maven:3.9-eclipse-temurin-17 sh -c 'mvn -q compile dependency:build-classpath -Dmdep.outputFile=/tmp/cp && java --add-opens java.base/java.lang=ALL-UNNAMED -cp "target/classes:$(cat /tmp/cp)" BackEnd.Java.JavaBasic.src.CglibProxyDemo'
// class CglibProxyDemo {

//     public static void main(String[] args) {
//         AliSmsService proxy = (AliSmsService) createProxy(AliSmsService.class);
//         proxy.send("java");
//     }
//     /**
//      * 创建代理对象。
//      *
//      * @param targetClass 目标类
//      * @return 代理对象
//      */
//     private static Object createProxy(Class<?> targetClass) {
//         Enhancer enhancer = new Enhancer();
//         enhancer.setClassLoader(targetClass.getClassLoader());
//         enhancer.setSuperclass(targetClass);
//         enhancer.setCallback(new DebugMethodInterceptor());
//         return enhancer.create();
//     }

//     public static class AliSmsService {
//         public String send(String message) {
//             System.out.println("send message:" + message);
//             return message;
//         }
//     }

//     private static class DebugMethodInterceptor implements MethodInterceptor {
//         @Override
//         public Object intercept(Object proxy, Method method, Object[] args, MethodProxy methodProxy)
//                 throws Throwable {
//             System.out.println("before method " + method.getName());
//             Object result = methodProxy.invokeSuper(proxy, args);
//             System.out.println("after method " + method.getName());
//             return result;
//         }
//     }
// }
