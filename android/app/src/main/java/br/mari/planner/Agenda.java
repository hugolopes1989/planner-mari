package br.mari.planner;

import android.Manifest;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** Lê e grava a agenda do próprio celular (a agenda Google sincronizada). Nada sai do aparelho. */
public class Agenda {
  static boolean permitido(Context c) {
    return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
  }

  static Set<String> desligadas(Context c) {
    String s = c.getSharedPreferences("mari", Context.MODE_PRIVATE).getString("gcal_off", "");
    return new HashSet<>(Arrays.asList(s.split(",")));
  }

  static String cor(int argb) { return String.format("#%06X", argb & 0xFFFFFF); }

  static JSONArray listas(Context c) {
    JSONArray a = new JSONArray();
    if (!permitido(c)) return a;
    String[] cols = {CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME,
      CalendarContract.Calendars.CALENDAR_COLOR, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.VISIBLE};
    try (Cursor q = c.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI, cols, null, null, CalendarContract.Calendars.ACCOUNT_NAME)) {
      while (q != null && q.moveToNext()) {
        if (q.getInt(5) == 0) continue;
        a.put(new JSONObject().put("id", String.valueOf(q.getLong(0))).put("nome", q.getString(1)).put("conta", q.getString(2))
          .put("cor", cor(q.getInt(3))).put("escreve", q.getInt(4) >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR));
      }
    } catch (Exception ignored) {}
    return a;
  }

  static long inicioDoDia(String ymd, TimeZone tz) throws Exception {
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US); f.setTimeZone(tz);
    return f.parse(ymd).getTime();
  }

  /** Eventos entre duas datas (inclusive), um item por dia. Campos: d, k (hora ou ""), t, cor, cal. */
  static List<JSONObject> eventos(Context c, String de, String ate) {
    List<JSONObject> out = new ArrayList<>();
    if (!permitido(c)) return out;
    try {
      TimeZone local = TimeZone.getDefault(), utc = TimeZone.getTimeZone("UTC");
      long ini = inicioDoDia(de, local), fim = inicioDoDia(ate, local) + 86400000L;
      Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
      ContentUris.appendId(b, ini - 86400000L); ContentUris.appendId(b, fim + 86400000L);
      String[] cols = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.DISPLAY_COLOR};
      Set<String> off = desligadas(c);
      SimpleDateFormat fd = new SimpleDateFormat("yyyy-MM-dd", Locale.US), fh = new SimpleDateFormat("HH:mm", Locale.US), fu = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
      fd.setTimeZone(local); fh.setTimeZone(local); fu.setTimeZone(utc);
      try (Cursor q = c.getContentResolver().query(b.build(), cols, null, null, CalendarContract.Instances.BEGIN)) {
        while (q != null && q.moveToNext()) {
          String cal = String.valueOf(q.getLong(4));
          if (off.contains(cal)) continue;
          String t = q.getString(0) == null ? "(sem título)" : q.getString(0);
          long bg = q.getLong(1), en = q.getLong(2);
          boolean allDay = q.getInt(3) == 1;
          String cor = cor(q.getInt(5));
          if (allDay) {
            Calendar dc = Calendar.getInstance(utc); dc.setTimeInMillis(bg);
            for (int n = 0; n < 62 && dc.getTimeInMillis() < Math.max(en, bg + 1); n++) {
              String d = fu.format(dc.getTime());
              if (d.compareTo(de) >= 0 && d.compareTo(ate) <= 0) out.add(new JSONObject().put("d", d).put("k", "").put("t", t).put("cor", cor).put("cal", cal));
              dc.add(Calendar.DAY_OF_MONTH, 1);
            }
          } else {
            String d = fd.format(bg);
            if (d.compareTo(de) >= 0 && d.compareTo(ate) <= 0) out.add(new JSONObject().put("d", d).put("k", fh.format(bg)).put("t", t).put("cor", cor).put("cal", cal));
          }
        }
      }
    } catch (Exception ignored) {}
    return out;
  }

  static boolean criar(Context c, String calId, String titulo, String data, String hora) {
    if (c.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) return false;
    try {
      ContentValues v = new ContentValues();
      v.put(CalendarContract.Events.CALENDAR_ID, Long.parseLong(calId));
      v.put(CalendarContract.Events.TITLE, titulo);
      if (hora == null || hora.isEmpty()) {
        long ini = inicioDoDia(data, TimeZone.getTimeZone("UTC"));
        v.put(CalendarContract.Events.DTSTART, ini); v.put(CalendarContract.Events.DTEND, ini + 86400000L);
        v.put(CalendarContract.Events.ALL_DAY, 1); v.put(CalendarContract.Events.EVENT_TIMEZONE, "UTC");
      } else {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        long ini = f.parse(data + " " + hora).getTime();
        v.put(CalendarContract.Events.DTSTART, ini); v.put(CalendarContract.Events.DTEND, ini + 3600000L);
        v.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
      }
      return c.getContentResolver().insert(CalendarContract.Events.CONTENT_URI, v) != null;
    } catch (Exception e) { return false; }
  }
}
