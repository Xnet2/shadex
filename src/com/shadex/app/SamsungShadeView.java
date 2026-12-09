package com.shadex.app;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Samsung One UI-style shade, one page: the date, brightness and volume side by side, rows of
 * four rounded-square tiles with their names under them, settings and power, then notifications.
 */
final class SamsungShadeView extends ControlsBase {
    private final ScrollView scroll;
    private final Tiles.HSlider bright, volume;
    private final TextView date;
    private final Map<String, Tiles.Square> tiles = new LinkedHashMap<>();
    private final Map<String, TextView> labels = new LinkedHashMap<>();

    SamsungShadeView(Context c, Panel p) {
        super(c, p);
        int side = Math.max(Ui.dp(c, 20), (p.sw - Ui.dp(c, 480)) / 2);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        scroll.setPadding(0, Panel.barHeight(c), 0, 0);
        scroll.setClipToPadding(true);
        col.setPadding(side, Ui.dp(c, 8), side, Ui.navBarHeight(c) + Ui.dp(c, 48));
        col.setOnClickListener(v -> panel.close());
        scroll.addView(col, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, -1));

        // The date, with settings and power on the other side.
        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        date = Ui.line(c, 17, look.text, 600);
        header.addView(date, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView gear = roundIcon(R.drawable.ic_cog);
        Ui.onTap(gear, () -> svc.launch(new Intent(Settings.ACTION_SETTINGS)));
        header.addView(gear, ControlCenterView.editParams(c));
        ImageView power = roundIcon(R.drawable.ic_power);
        Ui.onTap(power, () -> svc.closeThen(
                () -> svc.performGlobalAction(ShadeService.GLOBAL_ACTION_POWER_DIALOG)));
        header.addView(power, ControlCenterView.editParams(c));
        header.setPadding(Ui.dp(c, 4), 0, 0, 0);
        col.addView(header, mw(0));

        // Brightness and volume, two pills side by side.
        LinearLayout sliders = new LinearLayout(c);
        bright = new Tiles.HSlider(c, look, R.drawable.ic_sun);
        bright.listener = this::onBrightness;
        bright.onHold = this::onBrightnessHold;
        volume = new Tiles.HSlider(c, look, R.drawable.ic_volume);
        volume.listener = v -> Sys.setVolume(c, v);
        volume.onHold = () -> svc.launch(new Intent(Settings.Panel.ACTION_VOLUME));
        int gap = Ui.dp(c, 12);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, Ui.dp(c, 50), 1f);
        l1.setMarginEnd(gap / 2);
        sliders.addView(bright, l1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, Ui.dp(c, 50), 1f);
        l2.setMarginStart(gap / 2);
        sliders.addView(volume, l2);
        col.addView(sliders, mw(Ui.dp(c, 18)));

        // Tiles: four in a row, a rounded square with the name under it.
        List<String> ids = new ArrayList<>();
        for (String id : Catalog.load(c)) {
            if (available(id)) ids.add(id);
        }
        int width = p.sw - 2 * side;
        int size = Math.min(Ui.dp(c, 66), (int) ((width / 4f) * 0.74f));
        for (int i = 0; i < ids.size(); i += 4) {
            LinearLayout row = new LinearLayout(c);
            for (int k = i; k < i + 4; k++) {
                if (k >= ids.size()) {
                    row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                row.addView(tile(ids.get(k), size), new LinearLayout.LayoutParams(0, -2, 1f));
            }
            col.addView(row, mw(i == 0 ? Ui.dp(c, 22) : Ui.dp(c, 16)));
        }

        Tiles.Media media = new Tiles.Media(c, look, true);
        media.setCorner(Ui.dp(c, 26));
        col.addView(media, mw(Ui.dp(c, 20)));
        media.getLayoutParams().height = Ui.dp(c, 80);
        bindMedia(media, true);

        col.addView(new NotifList(c, p, scroll), mw(Ui.dp(c, 22)));
        refresh();
    }

    private View tile(String id, int size) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        Tiles.Square t = new Tiles.Square(c, look, Catalog.icon(id), 0);
        if (Catalog.isApp(id)) {
            Drawable d = appIcon(id);
            if (d != null) t.setRawIcon(d);
        }
        t.onCell(size);
        ((android.graphics.drawable.GradientDrawable) t.getBackground()).setCornerRadius(size * 0.3f);
        wire(t, id);
        tiles.put(id, t);
        box.addView(t, new LinearLayout.LayoutParams(size, size));
        TextView name = Ui.line(c, 12, look.text, 500);
        name.setGravity(Gravity.CENTER);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setText(Catalog.label(c, id));
        labels.put(id, name);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = Ui.dp(c, 6);
        nl.leftMargin = nl.rightMargin = Ui.dp(c, 2);
        box.addView(name, nl);
        return box;
    }

    private ImageView roundIcon(int res) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(look.roundBtnIcon));
        int ep = Ui.dp(c, 7);
        v.setPadding(ep, ep, ep, ep);
        v.setBackground(Ui.oval(look.roundBtn));
        Ui.press(v);
        return v;
    }

    private LinearLayout.LayoutParams mw(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = top;
        return lp;
    }

    @Override
    public ScrollView scroll() {
        return scroll;
    }

    @Override
    void refresh() {
        for (Map.Entry<String, Tiles.Square> e : tiles.entrySet()) {
            String id = e.getKey();
            if (Catalog.stateful(id)) e.getValue().setActive(on(id));
            if ("bt".equals(id)) {
                Sys.BtInfo bi = Sys.btInfo();
                e.getValue().icon.setImageResource(bi.connected ? R.drawable.ic_bt_connected : R.drawable.ic_bt);
                labels.get(id).setText(bi.connected && bi.battery >= 0 ? "Bluetooth " + bi.battery + "%" : "Bluetooth");
            }
        }
        if (!bright.dragging) bright.setValue(Sys.brightness(c));
        if (!volume.dragging) volume.setValue(Sys.volume(c));
        long now = System.currentTimeMillis();
        date.setText(DateFormat.format(
                DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now));
    }
}
