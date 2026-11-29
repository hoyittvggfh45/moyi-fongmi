package com.moyi.tv.ui;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.moyi.tv.R;
import com.moyi.tv.bean.Vod;
import com.moyi.tv.util.Ui;

import java.util.ArrayList;
import java.util.List;

public class VodAdapter extends RecyclerView.Adapter<VodAdapter.Holder> {

    public interface OnClick {
        void onClick(Vod vod);
    }

    private final List<Vod> items = new ArrayList<>();
    private final OnClick click;

    public VodAdapter(OnClick click) {
        this.click = click;
    }

    public void submit(List<Vod> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void append(List<Vod> list) {
        if (list == null || list.isEmpty()) return;
        int start = items.size();
        items.addAll(list);
        notifyItemRangeInserted(start, list.size());
    }

    public int size() {
        return items.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_vod, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Vod vod = items.get(position);
        int radius = Ui.dp(holder.itemView.getContext(), 8);
        if (TextUtils.isEmpty(vod.pic)) {
            holder.pic.setImageDrawable(null);
        } else {
            Glide.with(holder.pic).load(vod.pic).centerCrop()
                    .transform(new RoundedCorners(radius))
                    .placeholder(R.color.bg_card)
                    .error(R.color.bg_card)
                    .into(holder.pic);
        }
        holder.name.setText(vod.name);
        holder.remark.setText(vod.display());
        holder.itemView.setOnClickListener(v -> {
            if (click != null) click.onClick(vod);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView pic;
        final TextView name;
        final TextView remark;

        Holder(@NonNull View itemView) {
            super(itemView);
            pic = itemView.findViewById(R.id.pic);
            name = itemView.findViewById(R.id.name);
            remark = itemView.findViewById(R.id.remark);
        }
    }
}
