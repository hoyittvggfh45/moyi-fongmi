package com.moyi.tv.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.moyi.tv.R;
import com.moyi.tv.api.Site;
import com.moyi.tv.api.SitePack;

import java.util.ArrayList;
import java.util.List;

/** 站源列表弹层：像魔蚁那样把全部站点摊开，随点随换。 */
public class SiteSheet extends BottomSheetDialogFragment implements SitePack.Listener {

    public interface OnSiteSelected {
        void onSiteSelected(Site site);
    }

    private static final String ARG_CURRENT = "current";

    private RecyclerView list;
    private EditText search;
    private TextView count;
    private TextView tip;
    private SiteAdapter adapter;
    private String currentKey = "";
    private OnSiteSelected callback;

    public static SiteSheet create(String currentKey) {
        SiteSheet sheet = new SiteSheet();
        Bundle args = new Bundle();
        args.putString(ARG_CURRENT, currentKey == null ? "" : currentKey);
        sheet.setArguments(args);
        return sheet;
    }

    public void setOnSiteSelected(OnSiteSelected callback) {
        this.callback = callback;
    }

    private OnSiteSelected resolveCallback() {
        if (callback != null) return callback;
        Fragment parent = getParentFragment();
        if (parent instanceof OnSiteSelected) return (OnSiteSelected) parent;
        Context context = getContext();
        if (context instanceof OnSiteSelected) return (OnSiteSelected) context;
        return null;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        dialog.setOnShowListener(ignored -> {
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet == null) return;
            sheet.setBackgroundColor(Color.TRANSPARENT);
            int height = (int) (getResources().getDisplayMetrics().heightPixels * 0.88f);
            sheet.getLayoutParams().height = height;
            BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            behavior.setSkipCollapsed(true);
            behavior.setDraggable(true);
        });
        Window window = dialog.getWindow();
        if (window != null) window.setDimAmount(0.55f);
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.sheet_sites, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        if (getArguments() != null) currentKey = getArguments().getString(ARG_CURRENT, "");
        list = view.findViewById(R.id.list);
        search = view.findViewById(R.id.search);
        count = view.findViewById(R.id.count);
        tip = view.findViewById(R.id.tip);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SiteAdapter(site -> {
            OnSiteSelected target = resolveCallback();
            if (target != null) target.onSiteSelected(site);
            dismissAllowingStateLoss();
        });
        list.setAdapter(adapter);
        view.findViewById(R.id.rescan).setOnClickListener(v -> {
            tip.setText("正在重新扫描…");
            SitePack.get().refresh(requireContext(), true);
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count1, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count1) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                render(s == null ? "" : s.toString().trim());
            }
        });
        SitePack.get().addListener(this);
        render("");
    }

    @Override
    public void onDestroyView() {
        SitePack.get().removeListener(this);
        super.onDestroyView();
    }

    @Override
    public void onSitePackChanged() {
        if (!isAdded()) return;
        com.moyi.tv.util.Task.ui(() -> {
            if (!isAdded()) return;
            render(search == null ? "" : search.getText().toString().trim());
        });
    }

    private void render(String keyword) {
        if (list == null) return;
        List<Site> all = SitePack.get().sites();
        List<Site> filtered = new ArrayList<>();
        for (Site site : all) {
            if (keyword.isEmpty() || site.name.toLowerCase().contains(keyword.toLowerCase())) filtered.add(site);
        }
        adapter.submit(filtered, currentKey);
        count.setText(all.size() + " 站");
        tip.setText(SitePack.get().status());
    }

    private static class SiteAdapter extends RecyclerView.Adapter<SiteAdapter.Holder> {

        private final List<Site> items = new ArrayList<>();
        private final java.util.function.Consumer<Site> click;
        private String currentKey = "";

        SiteAdapter(java.util.function.Consumer<Site> click) {
            this.click = click;
        }

        void submit(List<Site> list, String currentKey) {
            items.clear();
            if (list != null) items.addAll(list);
            this.currentKey = currentKey == null ? "" : currentKey;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_site, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Site site = items.get(position);
            String name = site.name == null || site.name.isEmpty() ? site.key : site.name;
            holder.name.setText(name);
            holder.initial.setText(firstChar(name));
            String sub = site.className;
            if (sub != null && sub.contains(".")) sub = sub.substring(sub.lastIndexOf('.') + 1);
            holder.sub.setText(site.key.equals(currentKey) ? "当前使用 · " + sub : sub);
            holder.check.setVisibility(site.key.equals(currentKey) ? View.VISIBLE : View.GONE);
            holder.itemView.setOnClickListener(v -> click.accept(site));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private String firstChar(String value) {
            String text = value.replaceAll("[\\p{Cntrl}]", "").replace("🔞", "").trim();
            if (text.isEmpty()) return "#";
            return text.substring(0, 1).toUpperCase();
        }

        static class Holder extends RecyclerView.ViewHolder {
            final TextView name;
            final TextView sub;
            final TextView initial;
            final TextView check;

            Holder(@NonNull View view) {
                super(view);
                name = view.findViewById(R.id.name);
                sub = view.findViewById(R.id.sub);
                initial = view.findViewById(R.id.initial);
                check = view.findViewById(R.id.check);
            }
        }
    }
}
