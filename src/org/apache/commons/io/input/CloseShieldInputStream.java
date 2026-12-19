/* Licensed under the Apache License, Version 2.0. Minimal stub for BZip2. */
package org.apache.commons.io.input;
import java.io.FilterInputStream;
import java.io.InputStream;
public class CloseShieldInputStream extends FilterInputStream {
    private CloseShieldInputStream(InputStream in) { super(in); }
    public static CloseShieldInputStream wrap(InputStream in) {
        return in instanceof CloseShieldInputStream ? (CloseShieldInputStream) in
                : new CloseShieldInputStream(in);
    }
    @Override public void close() { /* perisai: tidak menutup aliran asli */ }
}
