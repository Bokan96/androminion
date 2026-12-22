package com.vdom.comms;

import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;

/**
 * Reads only the classes of the protocol between the engine and the app: the engine's own (com.vdom), strings,
 * numbers, collections and arrays of these. With a game on another phone the bytes come from outside, and a stream
 * with any other class (the usual way to attack Java serialization) is refused: Comms then closes the connection.
 */
public class SafeObjectInputStream extends ObjectInputStream {

    public SafeObjectInputStream(InputStream in) throws IOException {
        super(in);
    }

    @Override
    protected Class<?> resolveClass(ObjectStreamClass desc) throws IOException, ClassNotFoundException {
        if (!isAllowed(desc.getName())) {
            System.err.println("Comms: refused class " + desc.getName());
            throw new InvalidClassException(desc.getName(), "not a part of the protocol");
        }
        return super.resolveClass(desc);
    }

    @Override
    protected Class<?> resolveProxyClass(String[] interfaces) throws IOException {
        throw new InvalidClassException("proxy", "not a part of the protocol");
    }

    /** @param name a class name as in a stream, e.g. "java.lang.String", "[I" or "[Lcom.vdom.comms.MyCard;" */
    static boolean isAllowed(String name) {
        String type = name;
        while (type.startsWith("["))
            type = type.substring(1);
        if (type.length() == 1)
            return true; // an array of a primitive type
        if (type.startsWith("L") && type.endsWith(";"))
            type = type.substring(1, type.length() - 1);
        if (type.startsWith("com.vdom."))
            return true;
        if (type.startsWith("java.lang."))
            return !type.startsWith("java.lang.reflect.") && !type.startsWith("java.lang.invoke.");
        return type.startsWith("java.util.") && !type.startsWith("java.util.concurrent.") && !type.startsWith("java.util.logging.");
    }
}
