/**
 * 封装示例
 *  docker run --rm --mount "type=bind,source=${PWD}\BackEnd\Java\JavaBasic\src,target=/src,readonly" eclipse-temurin:17-jdk sh -c 'javac -encoding UTF-8 -d /tmp /src/02Encapsulation.java && java -cp /tmp BackEnd.Java.JavaBasic.src.Student'
 */

//封装（Encapsulation）示例
// 通过封装可以保护对象的状态，避免外部直接修改字段，提供受控的访问方式
package BackEnd.Java.JavaBasic.src;

class Student {

    // private 隐藏对象状态，避免外部直接修改字段
    private String name;
    private int age;

    // 通过 public 方法向外提供受控的读取入口
    public String getName() {
        return name;
    }

    // 通过公开方法集中控制字段修改
    public void setName(String name) {
        this.name = name;
    }

    // 提供受控的读取入口 （得到年龄）
    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        // 先校验输入，避免对象进入非法状态
        if (age < 0) {
            throw new IllegalArgumentException(
                "年龄不能为负数"
            );
        }

        // 校验通过后再更新对象状态
        this.age = age;
    }

    public static void main(String[] args) {
        Student student = new Student();

        student.setName("Tom");
        student.setAge(20);

        System.out.println(student.getAge()); // 20
        System.out.println(student.getName()); // Tom
    }
}