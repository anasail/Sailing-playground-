package com.sailingplayground.lan;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * The race table on a local network. The phone that opens the table runs a small server;
 * the other phones connect to it from the game page. Every message from one phone is passed
 * on to all the others and to the game page of the phone that opened the table.
 */
@CapacitorPlugin(name = "LanTable")
public class LanTablePlugin extends Plugin implements MiniWs.Listener {

    private MiniWs server;

    @PluginMethod
    public void start(PluginCall call) {
        int port = call.getInt("port", 47610);
        stopServer();
        try {
            MiniWs s = new MiniWs(port, this);
            s.start();
            server = s;
            JSObject r = new JSObject();
            r.put("ip", MiniWs.localIp());
            r.put("port", port);
            call.resolve(r);
        } catch (Exception e) {
            server = null;
            call.reject("Could not open the table: " + e.getMessage());
        }
    }

    @PluginMethod
    public void stop(PluginCall call) {
        stopServer();
        call.resolve();
    }

    @PluginMethod
    public void send(PluginCall call) {
        String data = call.getString("data");
        String to = call.getString("to");
        MiniWs s = server;
        if (s != null && data != null) {
            if (to != null) s.send(to, data);
            else s.broadcast(data, null);
        }
        call.resolve();
    }

    @PluginMethod
    public void ip(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ip", MiniWs.localIp());
        call.resolve(r);
    }

    @Override
    public void onOpen(String id) {
        JSObject o = new JSObject();
        o.put("id", id);
        o.put("open", true);
        notifyListeners("peer", o);
    }

    @Override
    public void onMessage(String id, String text) {
        MiniWs s = server;
        if (s != null) s.broadcast(text, id);
        JSObject o = new JSObject();
        o.put("id", id);
        o.put("data", text);
        notifyListeners("message", o);
    }

    @Override
    public void onClose(String id) {
        JSObject o = new JSObject();
        o.put("id", id);
        o.put("open", false);
        notifyListeners("peer", o);
    }

    @Override
    protected void handleOnDestroy() {
        stopServer();
    }

    private void stopServer() {
        MiniWs s = server;
        server = null;
        if (s != null) s.stop();
    }
}
