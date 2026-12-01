package client.utils;

import java.io.*;

public class SerializationUtils {
    public static byte[] toByteArray(Object object) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ObjectOutputStream out = new ObjectOutputStream(bos);

        out.writeObject(object);
        out.flush();

        return bos.toByteArray();
    }

    public static Object fromByteArray(byte[] bytes)
            throws IOException, ClassNotFoundException {

        ByteArrayInputStream bis = new ByteArrayInputStream(bytes);
        ObjectInputStream in = new ObjectInputStream(bis);

        return in.readObject();
    }
}
