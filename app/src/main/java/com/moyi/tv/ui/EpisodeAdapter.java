package com.moyi.tv.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.moyi.tv.R;
import com.moyi.tv.bean.Episode;

import java.util.ArrayList;
import java.util.List;

public class EpisodeAdapter extends RecyclerView.Adapter<EpisodeAdapter.Holder> {

    public interface OnClick {
        void onClick(Episode episode, int index);
    }

    private final List<Episode> items = new ArrayList<>();
    private final OnClick click;
    private int selected = -1;

    public EpisodeAdapter(OnClick click) {
        this.click = click;
    }

    public void submit(List<Episode> list) {
        items.clear();
        if (list != null) items.addAll(list);
        selected = -1;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_episode, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Episode episode = items.get(position);
        holder.text.setText(episode.name);
        holder.text.setSelected(position == selected);
        holder.text.setOnClickListener(v -> {
            int previous = selected;
            selected = holder.getBindingAdapterPosition();
            notifyItemChanged(previous);
            notifyItemChanged(selected);
            if (click != null) click.onClick(episode, selected);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView text;

        Holder(@NonNull View itemView) {
            super(itemView);
            text = (TextView) itemView;
        }
    }
}
