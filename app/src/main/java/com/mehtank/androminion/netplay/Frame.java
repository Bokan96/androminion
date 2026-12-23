package com.mehtank.androminion.netplay;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * One message between the phones of a network game: a type and its content. On every connection the frames have the
 * same form: the type (1 byte), the length (4 bytes) and the content.
 *
 * The game itself goes through unchanged: the bytes of a seat's connection to the engine (see Comms) travel in DATA
 * frames. A guest's game screen can connect again after it lost the connection; every connection has a number, its
 * generation, so that bytes of an old one are dropped.
 */
public final class Frame {
    public enum Type {
        /** guest: name, app version, token from an earlier WELCOME or "" */
        JOIN,
        /** host: the guest's token, the host's name */
        WELCOME,
        /** host: why the guest can't join, see the REFUSED_ constants */
        REFUSE,
        /** host: the host's name and the seats, an empty name for a free one */
        LOBBY,
        /** host: the game starts, the guest opens the table */
        START,
        /** guest: the game screen has connected, generation */
        OPEN,
        /** both: generation and bytes of the seat's connection */
        DATA,
        /** both: the connection of this generation has ended */
        CLOSE,
        /** both: still there; nothing to answer */
        PING,
        /** both: leaves for good, with a reason */
        BYE
    }

    public static final String REFUSED_VERSION = "version", REFUSED_FULL = "full", REFUSED_NAME = "name",
            REFUSED_STARTED = "started", REFUSED_NOT_IN_GAME = "notInGame";
    public static final String BYE_ENDED = "ended", BYE_LEFT = "left";

    /** Larger frames are a broken or hostile connection */
    static final int MAX_LENGTH = 1 << 20;

    public final Type type;
    public final byte[] content;

    public Frame(Type type, byte[] content) {
        this.type = type;
        this.content = content;
    }

    /** A frame with these strings as its content */
    public static Frame strings(Type type, String... strings) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(strings.length);
            for (String s : strings)
                out.writeUTF(s == null ? "" : s);
        } catch (IOException e) {
            throw new IllegalStateException(e); // not with a byte array
        }
        return new Frame(type, bytes.toByteArray());
    }

    /** @return the strings of a frame made with strings() */
    public String[] strings() throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(content));
        int count = in.readInt();
        if (count < 0 || count > 64)
            throw new IOException("Too many strings");
        String[] strings = new String[count];
        for (int i = 0; i < count; i++)
            strings[i] = in.readUTF();
        return strings;
    }

    /** A frame with a generation and possibly bytes: OPEN, DATA and CLOSE */
    public static Frame generation(Type type, int generation, byte[] bytes, int length) {
        byte[] content = new byte[4 + length];
        content[0] = (byte) (generation >>> 24);
        content[1] = (byte) (generation >>> 16);
        content[2] = (byte) (generation >>> 8);
        content[3] = (byte) generation;
        if (length > 0)
            System.arraycopy(bytes, 0, content, 4, length);
        return new Frame(type, content);
    }

    public int generation() throws IOException {
        if (content.length < 4)
            throw new IOException("No generation");
        return ((content[0] & 0xFF) << 24) | ((content[1] & 0xFF) << 16) | ((content[2] & 0xFF) << 8) | (content[3] & 0xFF);
    }

    public void write(DataOutputStream out) throws IOException {
        out.writeByte(type.ordinal());
        out.writeInt(content.length);
        out.write(content);
    }

    public static Frame read(DataInputStream in) throws IOException {
        int type = in.readUnsignedByte();
        int length = in.readInt();
        if (type >= Type.values().length || length < 0 || length > MAX_LENGTH)
            throw new IOException("Not a frame");
        byte[] content = new byte[length];
        in.readFully(content);
        return new Frame(Type.values()[type], content);
    }

    public byte[] encode() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(5 + content.length);
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            write(out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.toByteArray();
    }

    public static Frame decode(byte[] bytes, int offset, int length) throws IOException {
        return read(new DataInputStream(new ByteArrayInputStream(bytes, offset, length)));
    }

    @Override
    public String toString() {
        return type + "(" + content.length + ")";
    }
}
