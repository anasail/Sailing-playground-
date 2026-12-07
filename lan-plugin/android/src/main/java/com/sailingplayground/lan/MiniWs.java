package com.sailingplayground.lan;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A very small WebSocket server for the race table on a local network: text messages only, no extensions.
 * It needs nothing but the Java that Android already has.
 */
public class MiniWs {

    public interface Listener {
        void onOpen(String id);
        void onMessage(String id, String text);
        void onClose(String id);
    }

    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final int MAX_MESSAGE = 4 * 1024 * 1024;

    private final int port;
    private final Listener listener;
    private final Map<String, Peer> peers = new ConcurrentHashMap<>();
    private final AtomicInteger counter = new AtomicInteger();
    private volatile ServerSocket server;
    private volatile boolean running;

    public MiniWs(int port, Listener listener) {
        this.port = port;
        this.listener = listener;
    }

    public void start() throws IOException {
        ServerSocket s = new ServerSocket();
        s.setReuseAddress(true);
        s.bind(new InetSocketAddress(port));
        server = s;
        running = true;
        Thread t = new Thread(this::acceptLoop, "race-table-accept");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
        }
        for (Peer p : peers.values()) p.close();
        peers.clear();
    }

    public void send(String id, String text) {
        Peer p = peers.get(id);
        if (p != null) p.send(text);
    }

    /** Sends to every connected phone, except the one named (null: to all). */
    public void broadcast(String text, String exceptId) {
        for (Peer p : peers.values()) {
            if (exceptId == null || !exceptId.equals(p.id)) p.send(text);
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket sock = server.accept();
                sock.setTcpNoDelay(true);
                sock.setKeepAlive(true);
                Peer p = new Peer("p" + counter.incrementAndGet(), sock);
                Thread t = new Thread(p, "race-table-" + p.id);
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                if (!running) return;
            }
        }
    }

    private final class Peer implements Runnable {
        final String id;
        final Socket sock;
        private OutputStream out;
        private volatile boolean open;

        Peer(String id, Socket sock) {
            this.id = id;
            this.sock = sock;
        }

        @Override
        public void run() {
            try {
                InputStream in = sock.getInputStream();
                out = sock.getOutputStream();
                String key = readHandshake(in);
                if (key == null) {
                    out.write("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    return;
                }
                MessageDigest sha = MessageDigest.getInstance("SHA-1");
                String accept = android64(sha.digest((key + GUID).getBytes(StandardCharsets.US_ASCII)));
                out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();
                open = true;
                peers.put(id, this);
                listener.onOpen(id);
                readFrames(in);
            } catch (Exception ignored) {
            } finally {
                boolean was = open;
                close();
                peers.remove(id);
                if (was) listener.onClose(id);
            }
        }

        private String readHandshake(InputStream in) throws IOException {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            int state = 0;
            while (state < 4) {
                int b = in.read();
                if (b < 0 || buf.size() > 16384) return null;
                buf.write(b);
                if (b == (state % 2 == 0 ? '\r' : '\n')) state++;
                else state = b == '\r' ? 1 : 0;
            }
            String key = null;
            for (String line : new String(buf.toByteArray(), StandardCharsets.ISO_8859_1).split("\r\n")) {
                int c = line.indexOf(':');
                if (c > 0 && line.substring(0, c).trim().equalsIgnoreCase("Sec-WebSocket-Key")) key = line.substring(c + 1).trim();
            }
            return key;
        }

        private void readFrames(InputStream in) throws IOException {
            ByteArrayOutputStream message = new ByteArrayOutputStream();
            while (running && open) {
                int b0 = in.read();
                int b1 = in.read();
                if (b0 < 0 || b1 < 0) return;
                boolean fin = (b0 & 0x80) != 0;
                int opcode = b0 & 0x0F;
                boolean masked = (b1 & 0x80) != 0;
                long len = b1 & 0x7F;
                if (len == 126) {
                    len = ((long) readByte(in) << 8) | readByte(in);
                } else if (len == 127) {
                    len = 0;
                    for (int i = 0; i < 8; i++) len = (len << 8) | readByte(in);
                }
                if (len < 0 || len > MAX_MESSAGE) return;
                byte[] mask = new byte[4];
                if (masked) readFully(in, mask);
                byte[] data = new byte[(int) len];
                readFully(in, data);
                if (masked) for (int i = 0; i < data.length; i++) data[i] ^= mask[i & 3];
                if (opcode == 0x8) return;                       // close
                if (opcode == 0x9) { frame(0xA, data); continue; }   // ping -> pong
                if (opcode == 0xA) continue;                      // pong
                if (opcode == 0x1 || opcode == 0x0) {
                    if (message.size() + data.length > MAX_MESSAGE) return;
                    message.write(data, 0, data.length);
                    if (fin) {
                        String text = new String(message.toByteArray(), StandardCharsets.UTF_8);
                        message.reset();
                        listener.onMessage(id, text);
                    }
                }
            }
        }

        private int readByte(InputStream in) throws IOException {
            int b = in.read();
            if (b < 0) throw new IOException("closed");
            return b;
        }

        private void readFully(InputStream in, byte[] buf) throws IOException {
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) throw new IOException("closed");
                off += n;
            }
        }

        void send(String text) {
            if (!open) return;
            try {
                frame(0x1, text.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                close();
            }
        }

        private synchronized void frame(int opcode, byte[] data) throws IOException {
            ByteArrayOutputStream f = new ByteArrayOutputStream(data.length + 10);
            f.write(0x80 | opcode);
            if (data.length < 126) {
                f.write(data.length);
            } else if (data.length < 65536) {
                f.write(126);
                f.write(data.length >> 8);
                f.write(data.length & 0xFF);
            } else {
                f.write(127);
                for (int i = 7; i >= 0; i--) f.write((int) (((long) data.length >> (8 * i)) & 0xFF));
            }
            f.write(data, 0, data.length);
            out.write(f.toByteArray());
            out.flush();
        }

        void close() {
            open = false;
            try {
                sock.close();
            } catch (IOException ignored) {
            }
        }
    }

    /** Base64 without java.util.Base64, which older Android versions do not have. */
    private static String android64(byte[] d) {
        final String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i += 3) {
            int b0 = d[i] & 0xFF, b1 = i + 1 < d.length ? d[i + 1] & 0xFF : 0, b2 = i + 2 < d.length ? d[i + 2] & 0xFF : 0;
            sb.append(abc.charAt(b0 >> 2)).append(abc.charAt(((b0 & 3) << 4) | (b1 >> 4)));
            sb.append(i + 1 < d.length ? abc.charAt(((b1 & 15) << 2) | (b2 >> 6)) : '=');
            sb.append(i + 2 < d.length ? abc.charAt(b2 & 63) : '=');
        }
        return sb.toString();
    }

    /** This phone's address on the Wi-Fi or on its own hotspot, or an empty text when there is none. */
    public static String localIp() {
        String fallback = "";
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String name = ni.getName() == null ? "" : ni.getName().toLowerCase();
                boolean wifi = name.startsWith("wlan") || name.startsWith("swlan") || name.startsWith("ap") || name.contains("softap") || name.startsWith("eth");
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    if (wifi) return a.getHostAddress();
                    if (fallback.isEmpty()) fallback = a.getHostAddress();
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}
