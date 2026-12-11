# Gurux Common for Java

Shared media interfaces, receive buffering and communication utilities for Gurux
Media components and the Gurux Device Framework. Applications use a concrete
transport, such as GXNet or GXSerial, alongside this library. Common itself does
not open sockets or serial ports.

## Requirements and Maven dependency

The library targets Java 8. Building requires a JDK and Maven 3.6.3 or newer.
The current development version in this checkout is `2.0.1-SNAPSHOT`; this does
not imply that the snapshot is available from a public repository.

```xml
<dependency>
  <groupId>org.gurux</groupId>
  <artifactId>gurux.common</artifactId>
  <version>2.0.1-SNAPSHOT</version>
</dependency>
```

Use a published version available in your repository, or install this checkout
locally with `mvn install -P'!releases'`. See the [build guide](docs/building.md)
for verification commands and release-profile precautions.

## Receive buffer example

This standalone example assembles a packet whose CRLF terminator arrives in two
fragments. It uses no hardware or concrete transport.

```java
import gurux.common.ReceiveParameters;
import gurux.common.GXSynchronousMediaBase;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Demonstrates receiving a packet split across two input fragments. */
public final class ReceiveBufferExample {
    /** Prevents construction of this example. */
    private ReceiveBufferExample() { }

    /**
     * Receives and checks a CRLF-terminated packet without hardware.
     * @param args unused command-line arguments
     * @throws Exception if receive completion fails or times out
     */
    public static void main(String[] args) throws Exception {
        GXSynchronousMediaBase buffer = new GXSynchronousMediaBase(4096, 65536);
        buffer.open();
        try {
            ReceiveParameters<byte[]> reply = new ReceiveParameters<>(byte[].class);
            reply.setEop(new byte[] {13, 10});
            reply.setWaitTime(1000);
            CompletableFuture<Boolean> received = buffer.receiveAsync(reply);
            buffer.appendData(new byte[] {1, 13}, 0, 2);
            buffer.appendData(new byte[] {10, 9}, 0, 2);
            if (!received.get(2, TimeUnit.SECONDS)
                    || !Arrays.equals(new byte[] {1, 13, 10}, reply.getReply())
                    || !Arrays.equals(new byte[] {9}, buffer.getReceivedData())) {
                throw new AssertionError("Unexpected packet or unread bytes");
            }
        } finally {
            buffer.close();
        }
    }
}
```

`appendData(data, offset, count)` copies the selected input into owned storage.
Receive byte storage is allocated on the first accepted nonempty append. The
example's 64 KiB limit bounds unread bytes, not accumulated replies or queued
receive operations. Each connection should own its own buffer.

## Documentation

- [Receive conditions, buffering and lifecycle](docs/receive-buffer.md)
- [Asynchronous media and cancellation](docs/async-media.md)
- [Java naming migration and compatibility exceptions](docs/java-naming.md)
- [Building, tests and JavaDoc](docs/building.md)
- [Automatic POM version increments after push](docs/versioning.md)
- [Localized messages for Common and other components](docs/localization.md)
- [Project instruction compliance](docs/project-compliance.md)

GX-prefixed classes are the API and are not deprecated. Redundant alternate
classes have been removed; see the naming migration guide for replacements.
Read the receive migration notes before upgrading: a zero wait now polls,
strings use UTF-8, and receive replies support `byte[]` and `String`.
Asynchronous transports must implement `IGXAsyncMedia` explicitly.

## Licensing and support

The library is available under GPL-2.0-only or a separate Gurux commercial
license. See [LICENSE](LICENSE) and the
[commercial licensing reference](LICENSES/LicenseRef-Gurux-Commercial).
The reference file does not grant a commercial license.

Project information and support: [Gurux](https://www.gurux.fi/),
[Gurux forum](https://www.gurux.fi/forum).
