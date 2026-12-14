package com.example.flowq;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

public class RecentAdapter extends
        RecyclerView.Adapter<RecentAdapter.ActivityViewHolder> {

    private final ArrayList<RecentActivity> activityList;

    public RecentAdapter(ArrayList<RecentActivity> activityList) {
        this.activityList = activityList;
    }

    @NonNull
    @Override
    public ActivityViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recent, parent, false);

        return new ActivityViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ActivityViewHolder holder, int position) {

        RecentActivity activity = activityList.get(position);

        holder.tvTitle.setText(activity.getTitle());
        holder.tvDescription.setText(activity.getDescription());
        holder.tvTime.setText(getTimeAgo(activity.getTimestamp()));

        String type = activity.getType() == null
                ? "" : activity.getType().toLowerCase();

        switch (type) {

            case "customer_joined":
                holder.tvIcon.setText("👤");
                break;

            case "token_served":
                holder.tvIcon.setText("✓");
                break;

            case "counter_paused":
                holder.tvIcon.setText("Ⅱ");
                break;

            case "counter_resumed":
                holder.tvIcon.setText("▶");
                break;

            case "booking_received":
                holder.tvIcon.setText("▣");
                break;

            case "queue_created":
                holder.tvIcon.setText("+");
                break;

            case "queue_updated":
                holder.tvIcon.setText("↻");
                break;

            default:
                holder.tvIcon.setText("●");
                break;
        }
    }

    private String getTimeAgo(long timestamp) {

        if (timestamp <= 0) {
            return "Recently";
        }

        long difference = System.currentTimeMillis() - timestamp;

        if (difference < 0) {
            return "Just now";
        }

        long minutes = TimeUnit.MILLISECONDS.toMinutes(difference);

        if (minutes < 1) {
            return "Just now";
        }

        if (minutes < 60) {
            return minutes + " min ago";
        }

        long hours = TimeUnit.MILLISECONDS.toHours(difference);

        if (hours < 24) {
            return hours + " hr ago";
        }

        long days = TimeUnit.MILLISECONDS.toDays(difference);

        return days + " days ago";
    }

    @Override
    public int getItemCount() {
        return activityList.size();
    }

    public static class ActivityViewHolder extends
            RecyclerView.ViewHolder {

        TextView tvIcon;
        TextView tvTitle;
        TextView tvDescription;
        TextView tvTime;

        public ActivityViewHolder(@NonNull View itemView) {
            super(itemView);

            tvIcon = itemView.findViewById(R.id.tvActivityIcon);
            tvTitle = itemView.findViewById(R.id.tvActivityTitle);
            tvDescription = itemView.findViewById(R.id.tvActivityDescription);
            tvTime = itemView.findViewById(R.id.tvActivityTime);
        }
    }
}