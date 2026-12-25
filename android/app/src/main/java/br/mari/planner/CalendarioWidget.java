package br.mari.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Calendário do mês no estilo da agenda: nome de cada compromisso no dia e barras para eventos de vários dias. */
public class CalendarioWidget extends AppWidgetProvider {
  static final String ANT = "br.mari.planner.CAL_ANT", PROX = "br.mari.planner.CAL_PROX", HOJE = "br.mari.planner.CAL_HOJE";

  static class Item { String t, cor, chave; boolean diaTodo; String k; }
  static class Seg { int c0, c1; Item it; }

  static void atualizarTodos(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (int id : m.getAppWidgetIds(new ComponentName(c, CalendarioWidget.class))) desenhar(c, m, id);
  }
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) desenhar(c, m, id); }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { desenhar(c, m, id); }

  @Override public void onReceive(Context c, Intent i) {
    super.onReceive(c, i);
    String a = i.getAction();
    if (!ANT.equals(a) && !PROX.equals(a) && !HOJE.equals(a)) return;
    SharedPreferences p = c.getSharedPreferences("mari", Context.MODE_PRIVATE);
    int off = HOJE.equals(a) ? 0 : p.getInt("cal_off", 0) + (ANT.equals(a) ? -1 : 1);
    p.edit().putInt("cal_off", Math.max(-12, Math.min(24, off))).apply();
    atualizarTodos(c);
  }

  static PendingIntent acao(Context c, String a, int req) {
    return PendingIntent.getBroadcast(c, req, new Intent(c, CalendarioWidget.class).setAction(a), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static void desenhar(Context c, AppWidgetManager m, int id) {
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_cal);
    SharedPreferences p = c.getSharedPreferences("mari", Context.MODE_PRIVATE);
    Calendar mes = Calendar.getInstance();
    mes.set(Calendar.DAY_OF_MONTH, 1);
    mes.add(Calendar.MONTH, p.getInt("cal_off", 0));
    String tit = new SimpleDateFormat("MMMM yyyy", new Locale("pt", "BR")).format(mes.getTime());
    v.setTextViewText(R.id.mesTit, tit.substring(0, 1).toUpperCase() + tit.substring(1));

    // Grade: começa no domingo antes do dia 1
    Calendar ini = (Calendar) mes.clone();
    ini.add(Calendar.DAY_OF_MONTH, -(ini.get(Calendar.DAY_OF_WEEK) - 1));
    int nd = mes.getActualMaximum(Calendar.DAY_OF_MONTH), lead = mes.get(Calendar.DAY_OF_WEEK) - 1;
    int linhas = (lead + nd + 6) / 7;
    SimpleDateFormat fy = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    String[] dias = new String[linhas * 7];
    Calendar k = (Calendar) ini.clone();
    for (int i = 0; i < dias.length; i++) { dias[i] = fy.format(k.getTime()); k.add(Calendar.DAY_OF_MONTH, 1); }

    Map<String, List<Item>> porDia = new HashMap<>();
    try {
      JSONObject evd = new JSONObject(p.getString("snap", "{}")).optJSONObject("evd");
      if (evd != null) for (String d : dias) {
        JSONArray l = evd.optJSONArray(d);
        for (int j = 0; l != null && j < l.length(); j++) {
          JSONObject o = l.getJSONObject(j);
          Item it = new Item(); it.t = o.optString("t"); it.cor = o.optString("cor", "#C69B2E"); it.diaTodo = o.optInt("a") == 1; it.k = o.optString("k"); it.chave = "p|" + it.t;
          porDia.computeIfAbsent(d, x -> new ArrayList<>()).add(it);
        }
      }
    } catch (Exception ignored) {}
    for (JSONObject g : Agenda.eventos(c, dias[0], dias[dias.length - 1])) {
      Item it = new Item(); it.t = g.optString("t"); it.cor = g.optString("cor"); it.k = g.optString("k"); it.diaTodo = it.k.isEmpty(); it.chave = "g|" + g.optString("cal") + "|" + it.t;
      porDia.computeIfAbsent(g.optString("d"), x -> new ArrayList<>()).add(it);
    }
    for (List<Item> l : porDia.values()) l.sort((a, b) -> a.diaTodo == b.diaTodo ? a.k.compareTo(b.k) : (a.diaTodo ? -1 : 1));

    Bundle op = m.getAppWidgetOptions(id);
    float dens = c.getResources().getDisplayMetrics().density, esc = Math.min(dens, 2.25f);
    int wdp = Math.max(op.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320) - 16, 200);
    int hdp = Math.max(op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 420) - 60, 160);
    v.setImageViewBitmap(R.id.cal, grade((int) (wdp * esc), (int) (hdp * esc), esc, dias, linhas, porDia, fy.format(mes.getTime()).substring(0, 7), fy.format(Calendar.getInstance().getTime())));

    Intent abrir = new Intent(c, MainActivity.class).putExtra("secao", "agenda").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    v.setOnClickPendingIntent(R.id.cal, PendingIntent.getActivity(c, 3, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    v.setOnClickPendingIntent(R.id.calNovo, PendingIntent.getActivity(c, 4, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    v.setOnClickPendingIntent(R.id.mesAnt, acao(c, ANT, 30));
    v.setOnClickPendingIntent(R.id.mesProx, acao(c, PROX, 31));
    v.setOnClickPendingIntent(R.id.mesTit, acao(c, HOJE, 32));
    m.updateAppWidget(id, v);
  }

  static int cor(String h) { try { return Color.parseColor(h); } catch (Exception e) { return Color.parseColor("#C69B2E"); } }

  static String caber(Paint p, String t, float w) {
    int n = p.breakText(t, true, w, null);
    return n >= t.length() ? t : t.substring(0, Math.max(0, n));
  }

  static Bitmap grade(int W, int H, float s, String[] dias, int linhas, Map<String, List<Item>> porDia, String ym, String hoje) {
    Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    Canvas cv = new Canvas(bm);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    float hw = 22 * s, cw = W / 7f, rh = (H - hw) / linhas;
    String[] sem = {"D", "S", "T", "Q", "Q", "S", "S"};
    p.setTextAlign(Paint.Align.CENTER); p.setTextSize(13 * s); p.setColor(Color.parseColor("#C9D3E6")); p.setTypeface(Typeface.DEFAULT);
    for (int i = 0; i < 7; i++) cv.drawText(sem[i], cw * i + cw / 2, hw * 0.72f, p);

    Paint linha = new Paint(); linha.setColor(Color.parseColor("#3A4B72")); linha.setStrokeWidth(Math.max(1, s * 0.7f));
    for (int r = 0; r <= linhas; r++) cv.drawLine(0, hw + rh * r, W, hw + rh * r, linha);
    for (int col = 1; col < 7; col++) cv.drawLine(cw * col, hw, cw * col, H, linha);

    float numT = 14 * s, chipH = 15 * s, gap = 2 * s, topoChip = numT * 1.55f;
    int lanes = Math.max(1, (int) ((rh - topoChip - 2 * s) / (chipH + gap)));
    Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setTextSize(chipH * 0.74f); tp.setColor(Color.WHITE);
    RectF rr = new RectF();

    for (int r = 0; r < linhas; r++) {
      float y0 = hw + rh * r;
      // números do dia
      for (int col = 0; col < 7; col++) {
        String d = dias[r * 7 + col];
        float cx = cw * col + cw / 2, cy = y0 + numT * 1.08f;
        boolean doMes = d.startsWith(ym);
        if (d.equals(hoje)) {
          p.setColor(Color.parseColor("#E5C158"));
          cv.drawCircle(cx, cy - numT * 0.35f, numT * 0.78f, p);
          p.setColor(Color.parseColor("#0E1D36"));
        } else p.setColor(doMes ? Color.WHITE : Color.parseColor("#7E8BA8"));
        p.setTextSize(numT); p.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText(String.valueOf(Integer.parseInt(d.substring(8))), cx, cy, p);
      }
      // segmentos da semana: eventos de dia inteiro viram barras contínuas
      List<Seg> segs = new ArrayList<>();
      Map<String, Integer> usados = new HashMap<>();
      for (int col = 0; col < 7; col++) {
        List<Item> l = porDia.get(dias[r * 7 + col]);
        if (l == null) continue;
        for (Item it : l) {
          String key = col + "#" + it.chave;
          if (usados.containsKey(key)) continue;
          int fim = col;
          if (it.diaTodo) {
            while (fim + 1 < 7) {
              List<Item> nx = porDia.get(dias[r * 7 + fim + 1]);
              boolean tem = false;
              if (nx != null) for (Item o : nx) if (o.diaTodo && o.chave.equals(it.chave)) { tem = true; break; }
              if (!tem) break;
              fim++; usados.put(fim + "#" + it.chave, 1);
            }
          }
          Seg sg = new Seg(); sg.c0 = col; sg.c1 = fim; sg.it = it; segs.add(sg);
        }
      }
      segs.sort((a, b) -> (b.c1 - b.c0) != (a.c1 - a.c0) ? (b.c1 - b.c0) - (a.c1 - a.c0) : a.c0 - b.c0);
      boolean[][] ocup = new boolean[lanes][7];
      int[] extra = new int[7];
      for (Seg sg : segs) {
        int lane = -1;
        for (int L = 0; L < lanes && lane < 0; L++) {
          boolean livre = true;
          for (int col = sg.c0; col <= sg.c1; col++) if (ocup[L][col]) { livre = false; break; }
          if (livre) lane = L;
        }
        if (lane < 0) { for (int col = sg.c0; col <= sg.c1; col++) extra[col]++; continue; }
        for (int col = sg.c0; col <= sg.c1; col++) ocup[lane][col] = true;
        float x0 = cw * sg.c0 + 2 * s, x1 = cw * (sg.c1 + 1) - 2 * s, cy0 = y0 + topoChip + lane * (chipH + gap);
        p.setColor(cor(sg.it.cor)); rr.set(x0, cy0, x1, cy0 + chipH);
        cv.drawRoundRect(rr, 3 * s, 3 * s, p);
        cv.drawText(caber(tp, sg.it.t, x1 - x0 - 6 * s), x0 + 3 * s, cy0 + chipH * 0.76f, tp);
      }
      // "+N" quando não cabe tudo
      p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(11 * s); p.setColor(Color.parseColor("#E5C158")); p.setTypeface(Typeface.DEFAULT_BOLD);
      for (int col = 0; col < 7; col++) if (extra[col] > 0) cv.drawText("+" + extra[col], cw * (col + 1) - 3 * s, y0 + rh - 3 * s, p);
      p.setTextAlign(Paint.Align.CENTER);
    }
    return bm;
  }
}
