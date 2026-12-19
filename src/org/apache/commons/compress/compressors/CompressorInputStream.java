/* Licensed under the Apache License, Version 2.0. Minimal stub for BZip2. */
package org.apache.commons.compress.compressors;
import java.io.FilterInputStream;
import java.io.InputStream;
public abstract class CompressorInputStream extends FilterInputStream {
    private long bytesRead;
    protected CompressorInputStream(InputStream in) { super(in); }
    protected CompressorInputStream() { super(null); }
    protected void count(int read) { if (read > 0) bytesRead += read; }
    public long getBytesRead() { return bytesRead; }
}
