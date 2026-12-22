package org.vulcao.probe;

import android.app.Instrumentation;
import android.os.Bundle;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/** Cliente de DNS de teste que roda em outro UID. Não é distribuído no APK. */
public class DnsProbe extends Instrumentation {
    private String hostname;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        hostname = args.getString("domain", "example.org");
        start();
    }

    @Override public void onStart() {
        Bundle out = new Bundle();
        try (DatagramSocket socket = new DatagramSocket()) {
            ByteArrayOutputStream query = new ByteArrayOutputStream();
            query.write(new byte[]{42,63,1,0,0,1,0,0,0,0,0,0});
            for (String label : hostname.split("\\.")) {
                byte[] ascii = label.getBytes(StandardCharsets.US_ASCII);
                query.write(ascii.length);
                query.write(ascii);
            }
            query.write(new byte[]{0,0,1,0,1});
            socket.connect(InetAddress.getByName("10.0.0.1"), 53);
            socket.setSoTimeout(6000);
            byte[] bytes = query.toByteArray();
            socket.send(new DatagramPacket(bytes, bytes.length));
            DatagramPacket reply = new DatagramPacket(new byte[2048], 2048);
            socket.receive(reply);
            byte[] answer = reply.getData();
            if (reply.getLength() < 12 || answer[0] != 42 || answer[1] != 63 || (answer[2] & 128) == 0) {
                throw new IllegalStateException("Resposta DNS inesperada");
            }
            out.putString("stream", "\nrcode=" + (answer[3] & 15) + " answers=" + ((answer[6] & 255) * 256 + (answer[7] & 255)) + "\n");
            finish(-1, out);
        } catch (Exception error) {
            out.putString("stream", "\nDNS probe: " + error.getClass().getSimpleName() + "\n");
            finish(0, out);
        }
    }
}
