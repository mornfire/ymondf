package org.jcodec.common.io;

import java.io.File;
import java.io.IOException;
import java.nio.channels.SeekableByteChannel;

public final class NIOUtils {
    private NIOUtils() {
    }

    public static SeekableByteChannel readableChannel(File file) throws IOException {
        throw new UnsupportedOperationException("compile-time stub");
    }
}
