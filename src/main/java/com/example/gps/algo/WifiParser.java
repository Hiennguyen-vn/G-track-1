package com.example.gps.algo;

import com.example.gps.model.WifiScanEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tien ich phan tich chuoi JSON "DuLieuWifi" thanh danh sach {@link WifiScanEntry}.
 *
 * <p>Du lieu dau vao la chuoi JSON da duoc escape (stringify) ben trong mot truong JSON khac.
 * Vi du:</p>
 * <pre>
 * "[{\"mac\":\"B8:29:03:38:27:E8\",\"rssi\":-84,\"chn\":8},
 *   {\"mac\":\"68:9E:29:2A:5A:9C\",\"rssi\":-95,\"chn\":16}]"
 * </pre>
 *
 * <p>Parser nay dung regex de trich xuat tung object, khong phu thuoc vao
 * Jackson de giu don gian va tranh van de voi escaped string.</p>
 */
public final class WifiParser {

    private WifiParser() {
    }

    // Regex bat tung cap key-value trong 1 WiFi object.
    // Chap nhan ca thu tu: mac/rssi/chn bat ky vi du lieu thuc te khong dam bao thu tu.
    private static final Pattern MAC_PATTERN =
            Pattern.compile("\"mac\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern RSSI_PATTERN =
            Pattern.compile("\"rssi\"\\s*:\\s*(-?\\d+)");
    private static final Pattern CHN_PATTERN =
            Pattern.compile("\"chn\"\\s*:\\s*(\\d+)");

    // Regex bat tung object {...} trong mang JSON
    private static final Pattern OBJECT_PATTERN =
            Pattern.compile("\\{[^}]+\\}");

    /**
     * Phan tich chuoi JSON "DuLieuWifi" thanh danh sach {@link WifiScanEntry}.
     *
     * @param duLieuWifi chuoi JSON (co the la null hoac rong)
     * @return danh sach WifiScanEntry (khong bao gio null, co the rong)
     */
    public static List<WifiScanEntry> parse(String duLieuWifi) {
        if (duLieuWifi == null || duLieuWifi.isBlank()) {
            return Collections.emptyList();
        }

        // Xu ly truong hop chuoi bi escape (stringify): thay \" thanh "
        String json = duLieuWifi.replace("\\\"", "\"");

        List<WifiScanEntry> result = new ArrayList<>();
        Matcher objMatcher = OBJECT_PATTERN.matcher(json);

        while (objMatcher.find()) {
            String obj = objMatcher.group();

            Matcher macMatcher = MAC_PATTERN.matcher(obj);
            Matcher rssiMatcher = RSSI_PATTERN.matcher(obj);
            Matcher chnMatcher = CHN_PATTERN.matcher(obj);

            if (macMatcher.find() && rssiMatcher.find()) {
                String mac = macMatcher.group(1);
                int rssi = Integer.parseInt(rssiMatcher.group(1));
                int chn = chnMatcher.find() ? Integer.parseInt(chnMatcher.group(1)) : 0;
                result.add(new WifiScanEntry(mac, rssi, chn));
            }
        }
        return result;
    }
}
