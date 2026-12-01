package BackEnd.Java.JavaBasic.src;

import java.io.*;

class TransientDemo {

    static class User implements Serializable {

        private static final long serialVersionUID = 1L;

        String username;
        transient String password;
        transient int loginCount;
        transient boolean authenticated;

        User(String username, String password) {
            this.username = username;
            this.password = password;
            this.loginCount = 5;
            this.authenticated = true;
        }
    }

    public static void main(String[] args) throws Exception {

        User user = new User("admin", "123456");

        ByteArrayOutputStream bos = new ByteArrayOutputStream();

        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(user);
        }

        User restored;

        try (ObjectInputStream ois = new ObjectInputStream(
                new ByteArrayInputStream(bos.toByteArray()))) {
            restored = (User) ois.readObject();
        }


        System.out.printf("{\"username\":%s,\"password\":%s,\"loginCount\":%d,\"authenticated\":%b}%n",
                jsonString(restored.username), jsonString(restored.password),
                restored.loginCount, restored.authenticated);
        System.out.println("Before serialization:");
        System.out.println(user.username);
        System.out.println(user.password);
        System.out.println(user.loginCount);
        System.out.println(user.authenticated);
        System.out.println("After serialization:");
        // 由于 password、loginCount 和 authenticated 是 transient 字段，它们不会被序列化
        // 因此在反序列化后，这些字段会恢复为默认值（null、0、false）
        System.out.println(restored.username);
        System.out.println(restored.password);
        System.out.println(restored.loginCount);
        System.out.println(restored.authenticated);
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') {
                json.append('\\').append(c);
            } else if (c < 0x20) {
                json.append(String.format("\\u%04x", (int) c));
            } else {
                json.append(c);
            }
        }
        return json.append('"').toString();
    }
}
