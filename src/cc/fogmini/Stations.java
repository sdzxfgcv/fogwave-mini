package cc.fogmini;

/** 电台数据源：从 kalarina-bit/Fogwave 提取，并补充 Radio Browser 已验证的备用直链 */
public final class Stations {
    public static final class Station {
        public final String id;
        public final String name;
        public final String bitrate;
        public final String mime;
        public final String uuid;          // Radio Browser stationuuid，用于直链失效时动态解析
        public final String[] urls;        // 按优先级排列，逐个回退

        Station(String id, String name, String bitrate, String mime, String uuid, String... urls) {
            this.id = id;
            this.name = name;
            this.bitrate = bitrate;
            this.mime = mime;
            this.uuid = uuid;
            this.urls = urls;
        }
    }

    public static final Station[] ALL = new Station[] {
        new Station("zip", "ZIP FM", "MP3 128k", "audio/mpeg", "12f74e09-6058-4c3e-9f01-076a16fb6407",
                "https://stream4.radijas.lt/zipfm",
                "https://stream1.zipfm.lt/zipfm128.mp3",
                "https://stream2.zipfm.lt/zipfm128.mp3"),
        new Station("powerhit", "Power Hit Radio", "AAC", "audio/aac", "",
                "https://stream.rcs.revma.com/f31w7e0fveuvv",
                "https://ice2.powerhitradio.lt/PHR_AAC",
                "https://ice.leviracloud.eu/phr192-mp3",
                "https://n02a-eu.rcs.revma.com/f31w7e0fveuvv"),
        new Station("powerhitgold", "Power Hit Radio Gold", "AAC", "audio/aac", "a752e600-6665-4583-b5a4-8fc6a6446e16",
                "https://stream.rcs.revma.com/asdpz3qfbhuvv",
                "https://stream.powerhitradio.lt/PHR_GOLD_AAC",
                "https://n12-eu.rcs.revma.com/asdpz3qfbhuvv"),
        new Station("rock", "Rock FM", "MP3 128k", "audio/mpeg", "",
                "https://stream4.radijas.lt/rockfm",
                "https://stream2.rockfm.lt/crf128.mp3"),
        new Station("relax", "Relax FM", "MP3 128k", "audio/mpeg", "311716b6-a375-4342-81da-3ae2c6fca8ad",
                "https://stream4.radijas.lt/relaxfm",
                "https://stream1.relaxfm.lt/relaxfm128.mp3"),
        new Station("lietus", "Lietus", "MP3 192k", "audio/mpeg", "51c0ab24-9bb6-4e9b-a4a6-418c06a2897a",
                "https://stream.m-1.fm/lietus/mp3",
                "https://stream.m-1.fm/lietus/aacp64",
                "http://radio.m-1.fm/lietus/MP3320"),
        new Station("m1", "M-1", "MP3 192k", "audio/mpeg", "c8bc598e-5783-4e43-9aaa-6ae4153b490d",
                "https://stream.m-1.fm/m1/mp3",
                "https://stream.m-1.fm/m1/aacp64"),
        new Station("plus", "M-1 Plius", "MP3 192k", "audio/mpeg", "330c6d80-ed43-4210-a0dd-6496e10ee966",
                "https://radio.m-1.fm/m1plius/mp3",
                "https://radio.m-1.fm/m1plius/aacp64"),
        new Station("goldfm", "Gold FM", "MP3 192k", "audio/mpeg", "263460df-4482-4802-b4eb-8b5c26bcde4f",
                "https://stream.goldfm.lt/goldfm.mp3",
                "https://stream.goldfm.lt/goldfm.aac"),
        new Station("rc", "RC", "MP3 128k", "audio/mpeg", "b56671bc-2a27-40a2-84ac-5c474217ca8c",
                "https://stream1.rc.lt/rc128.mp3",
                "https://stream2.rc.lt/rc128.mp3"),
        new Station("lrt", "LRT Radijas", "MP3", "audio/mpeg", "9d7164f4-a886-4b05-be3c-f54229e443f4",
                "https://lrt-cast.lrt.lt/lrt_radijas",
                "https://stream-live.lrt.lt/radijas/master.m3u8"),
        new Station("ziniu", "Žinių radijas", "MP3 320k", "audio/mpeg", "961eed0d-0601-11e8-ae97-52543be04c81",
                "https://netradio.ziniur.lt/ziniur.mp3?n=975355",
                "http://netradio.ziniur.lt:8000/ziniur.mp3",
                "http://netradio.ziniur.lt/ziniur_64.mp3"),
        new Station("lr1", "Latvijas Radio 1", "AAC 128k", "video/mp2t", "09157387-068a-42c9-8027-9822469388a4",
                "https://muste.latvijasradio.lv/shoutcast/mp4:lr1a.stream/playlist.m3u8",
                "http://lr1mp1.latvijasradio.lv:8012/"),
        new Station("lr2", "Latvijas Radio 2", "AAC 160k", "video/mp2t", "e47ce4b2-b15d-4ef4-b345-2a7cb3344cc3",
                "https://muste.latvijasradio.lv/shoutcast/mp4:lr2a.stream/playlist.m3u8",
                "https://5a44e5b800a41.streamlock.net/shoutcast/mp4:lr2a.stream/playlist.m3u8",
                "http://lr2mp1.latvijasradio.lv:8002/")
    };

    public static Station find(String id) {
        if (id == null) return null;
        for (Station s : ALL) if (s.id.equals(id)) return s;
        return null;
    }
}
