package io.github.gggscript.commonnotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

public class HttpTest {
    private interface Answer {
        void write(int request, OutputStream out) throws IOException;
    }

    private final AtomicInteger requests = new AtomicInteger();
    private ServerSocket server;

    @Before
    public void start() throws IOException {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
    }

    @After
    public void stop() throws IOException {
        server.close();
    }

    private String serve(Answer answer) {
        new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket socket = server.accept()) {
                    socket.getInputStream().read(new byte[8_192]);
                    answer.write(requests.incrementAndGet(), socket.getOutputStream());
                } catch (IOException ignored) {
                    // The client gave up, or the test is over.
                }
            }
        }).start();
        return "http://" + server.getInetAddress().getHostAddress() + ":" + server.getLocalPort() + "/";
    }

    private static void write(OutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void triesAgainAfterAServerError() throws IOException {
        String url = serve((request, out) -> write(out, request == 1
                ? "HTTP/1.1 503 Busy\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                : "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nhi"));
        assertEquals("hi", Http.send("GET", url, null));
    }

    @Test
    public void sendsAWriteOnlyOnce() {
        String url = serve((request, out) ->
                write(out, "HTTP/1.1 503 Busy\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"));
        assertThrows(Http.StatusException.class, () -> Http.send("POST", url, "{}"));
        assertEquals(1, requests.get());
    }

    @Test(timeout = 20_000)
    public void givesUpOnAnEndlessAnswer() {
        String url = serve((request, out) -> {
            write(out, "HTTP/1.1 200 OK\r\nConnection: close\r\n\r\n");
            while (true) out.write(new byte[65_536]);
        });
        assertThrows(IOException.class, () -> Http.send("POST", url, "{}"));
    }
}
