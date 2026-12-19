/* Licensed under the Apache License, Version 2.0. Minimal stub for BZip2. */
package org.apache.commons.io.input;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
public class CountingInputStream extends FilterInputStream {
    private long count;
    public CountingInputStream(InputStream in) { super(in); }
    @Override public int read() throws IOException {
        int r = super.read(); if (r != -1) count++; return r;
    }
    @Override public int read(byte[] b, int off, int len) throws IOException {
        int r = super.read(b, off, len); if (r > 0) count += r; return r;
    }
    public long getByteCount() { return count; }
}
