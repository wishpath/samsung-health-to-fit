package org.sa;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class FitContent {
    private ByteArrayOutputStream output;

    public FitContent () {
        this.output = new ByteArrayOutputStream();
    }

    public FitContent write(long value, int bytes) {
        for (int index = 0; index < bytes; index++)
            output.write((int) (value >> (8 * index)) & 255);
        return this;
    }

    public FitContent write(int value) {
        write(value, Mat.minBytes(value));
        return this;
    }

    public FitContent write(byte[] bytes) {
        try {
            output.write(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return this;
    }

    public byte[] toByteArray() {
        return output.toByteArray();
    }

    public void reset() {
        output.reset();
    }

    public FitContent defineMessage(int localType, int globalType, int... fields) {
        output.write(0x40 | localType);
        output.write(0); output.write(0);
        write(globalType, 2);
        output.write(fields.length / 3);
        for (int field : fields) output.write(field);
        return this;
    }

    public int calculateCrc(int crc, int value) {
        int[] table = {0, 0xCC01, 0xD801, 0x1400, 0xF001, 0x3C00, 0x2800, 0xE401, 0xA001, 0x6C00, 0x7800, 0xB401, 0x5000, 0x9C01, 0x8801, 0x4400};
        crc = ((crc >> 4) & 0x0FFF) ^ table[crc & 15] ^ table[value & 15];
        return ((crc >> 4) & 0x0FFF) ^ table[crc & 15] ^ table[(value >> 4) & 15];
    }
}
