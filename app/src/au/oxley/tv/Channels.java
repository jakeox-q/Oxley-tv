package au.oxley.tv;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The channel list, and the clock that decides what's on. */
final class Channels {

    static final class Item {
        final String title, url;
        final double dur;
        Item(String title, String url, double dur) { this.title = title; this.url = url; this.dur = dur; }
    }

    static final class Channel {
        final int number;
        final String name;
        final List<Item> items;
        Channel(int number, String name, List<Item> items) { this.number = number; this.name = name; this.items = items; }
    }

    /** What a channel is showing right now. */
    static final class Slot {
        Item item, next;
        double offset;      // seconds into item
        double remaining;   // seconds until next starts
    }

    final long epoch;
    final List<Channel> list;

    private Channels(long epoch, List<Channel> list) { this.epoch = epoch; this.list = list; }

    static Channels parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        long epoch = root.getLong("epoch");
        JSONArray chans = root.getJSONArray("channels");
        List<Channel> list = new ArrayList<>();
        for (int i = 0; i < chans.length(); i++) {
            JSONObject c = chans.getJSONObject(i);
            JSONArray its = c.getJSONArray("items");
            List<Item> items = new ArrayList<>();
            for (int j = 0; j < its.length(); j++) {
                JSONObject it = its.getJSONObject(j);
                double dur = it.getDouble("dur");
                String url = it.getString("url");
                if (dur > 1 && url.startsWith("http")) items.add(new Item(it.optString("title", ""), url, dur));
            }
            if (!items.isEmpty()) list.add(new Channel(c.getInt("number"), c.getString("name"), items));
        }
        if (list.isEmpty()) throw new JSONException("no channels");
        return new Channels(epoch, list);
    }

    int indexOfNumber(int number) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).number == number) return i;
        return -1;
    }

    /**
     * Works out what is on at nowMs, like a broadcast schedule that has been looping since epoch.
     * Items that failed to play are treated as if they weren't in the lineup. Returns null if none are left.
     */
    Slot at(Channel c, long nowMs, Set<String> bad) {
        List<Item> good = new ArrayList<>();
        double total = 0;
        for (Item it : c.items) if (!bad.contains(it.url)) { good.add(it); total += it.dur; }
        if (good.isEmpty()) return null;
        double t = (nowMs / 1000.0 - epoch) % total;
        if (t < 0) t += total;
        for (int i = 0; i < good.size(); i++) {
            Item it = good.get(i);
            if (t < it.dur || i == good.size() - 1) {
                Slot s = new Slot();
                s.item = it;
                s.offset = Math.min(t, it.dur);
                s.remaining = it.dur - s.offset;
                s.next = good.get((i + 1) % good.size());
                return s;
            }
            t -= it.dur;
        }
        return null;
    }
}
