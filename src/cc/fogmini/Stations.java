package cc.fogmini;

/** 电台数据源：从 kalarina-bit/Fogwave 的 RadioRepository.kt 提取的直播流 API */
public final class Stations {
    public static final class Station {
        public final String id;
        public final String name;
        public final String url;
        public final String bitrate;

        Station(String id, String name, String url, String bitrate) {
            this.id = id;
            this.name = name;
            this.url = url;
            this.bitrate = bitrate;
        }
    }

    public static final Station[] ALL = new Station[] {
        new Station("zip", "ZIP FM", "https://stream4.radijas.lt/zipfm", "MP3"),
        new Station("powerhit", "Power Hit Radio", "https://stream.rcs.revma.com/f31w7e0fveuvv", "AAC"),
        new Station("powerhitgold", "Power Hit Radio Gold", "https://stream.rcs.revma.com/asdpz3qfbhuvv", "AAC"),
        new Station("rock", "Rock FM", "https://stream4.radijas.lt/rockfm", "MP3"),
        new Station("relax", "Relax FM", "https://stream4.radijas.lt/relaxfm", "MP3"),
        new Station("lietus", "Lietus", "https://stream.m-1.fm/lietus/aacp64", "AAC 64k"),
        new Station("m1", "M-1", "https://stream.m-1.fm/m1/aacp64", "AAC 64k"),
        new Station("plus", "M-1 Plius", "https://radio.m-1.fm/m1plius/aacp64", "AAC 64k"),
        new Station("goldfm", "Gold FM", "https://stream.goldfm.lt/goldfm.aac", "AAC"),
        new Station("rc", "RC", "https://stream1.rc.lt/rc128.mp3", "MP3 128k"),
        new Station("lrt", "LRT Radijas", "https://lrt-cast.lrt.lt/lrt_radijas", "MP3"),
        new Station("ziniu", "Žinių radijas", "https://netradio.ziniur.lt/ziniur.mp3?n=975355", "MP3"),
        new Station("lr1", "Latvijas Radio 1", "https://muste.latvijasradio.lv/shoutcast/mp4:lr1a.stream/playlist.m3u8", "HLS"),
        new Station("lr2", "Latvijas Radio 2", "https://muste.latvijasradio.lv/shoutcast/mp4:lr2a.stream/playlist.m3u8", "HLS")
    };

    public static Station find(String id) {
        if (id == null) return null;
        for (Station s : ALL) if (s.id.equals(id)) return s;
        return null;
    }
}
