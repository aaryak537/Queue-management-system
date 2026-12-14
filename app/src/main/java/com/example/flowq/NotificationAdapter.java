package com.example.flowq;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DatabaseReference;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {

    private final ArrayList<NotificationModel> notificationList;
    private final DatabaseReference notificationsReference;

    public NotificationAdapter(
            ArrayList<NotificationModel> notificationList,
            DatabaseReference notificationsReference) {

        this.notificationList = notificationList;
        this.notificationsReference = notificationsReference;
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);

        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull NotificationViewHolder holder, int position) {

        NotificationModel notification = notificationList.get(position);

        holder.tvTitle.setText(notification.getTitle());
        holder.tvMessage.setText(notification.getMessage());
        holder.tvTime.setText(formatTime(notification.getTimestamp()));

        if (notification.isRead()) {
            holder.unreadDot.setVisibility(View.GONE);
            holder.notificationCard.setAlpha(0.75f);
        } else {
            holder.unreadDot.setVisibility(View.VISIBLE);
            holder.notificationCard.setAlpha(1.0f);
        }

        String type = notification.getType();

        if (type == null) {
            type = "";
        }

        switch (type) {
            case "QUEUE_UPDATE":
            case "TOKEN_UPDATE":
                holder.ivIcon.setImageResource(R.drawable.ic_notification);
                break;

            case "WELCOME":
                holder.ivIcon.setImageResource(R.drawable.ic_welcome);
                break;

            case "PROMOTION":
            case "FEATURE":
                holder.ivIcon.setImageResource(R.drawable.ic_new);
                break;

            default:
                holder.ivIcon.setImageResource(R.drawable.ic_info);
                break;
        }

        holder.notificationCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {

                int currentPosition = holder.getBindingAdapterPosition();

                if (currentPosition == RecyclerView.NO_POSITION) {
                    return;
                }

                NotificationModel currentNotification =
                        notificationList.get(currentPosition);

                if (!currentNotification.isRead()) {

                    currentNotification.setRead(true);

                    notificationsReference
                            .child(currentNotification.getNotificationId())
                            .child("isRead")
                            .setValue(true);

                    notifyItemChanged(currentPosition);
                }
            }
        });
    }

    @Override
    public int getItemCount() {
        return notificationList.size();
    }

    private String formatTime(long timestamp) {

        if (timestamp <= 0) {
            return "Just now";
        }

        long difference = System.currentTimeMillis() - timestamp;

        if (difference < 0) {
            difference = 0;
        }

        long seconds = TimeUnit.MILLISECONDS.toSeconds(difference);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(difference);
        long hours = TimeUnit.MILLISECONDS.toHours(difference);
        long days = TimeUnit.MILLISECONDS.toDays(difference);

        if (seconds < 60) {
            return "Just now";
        } else if (minutes < 60) {
            return minutes + (minutes == 1 ? " min ago" : " mins ago");
        } else if (hours < 24) {
            return hours + (hours == 1 ? " hour ago" : " hours ago");
        } else if (days < 7) {
            return days + (days == 1 ? " day ago" : " days ago");
        } else {
            return android.text.format.DateFormat.format(
                    "dd MMM yyyy", timestamp).toString();
        }
    }

    static class NotificationViewHolder extends RecyclerView.ViewHolder {

        LinearLayout notificationCard;
        ImageView ivIcon;
        TextView tvTitle;
        TextView tvMessage;
        TextView tvTime;
        View unreadDot;

        public NotificationViewHolder(@NonNull View itemView) {
            super(itemView);

            notificationCard = itemView.findViewById(R.id.notificationCard);
            ivIcon = itemView.findViewById(R.id.ivNotificationIcon);
            tvTitle = itemView.findViewById(R.id.tvNotificationTitle);
            tvMessage = itemView.findViewById(R.id.tvNotificationMessage);
            tvTime = itemView.findViewById(R.id.tvNotificationTime);
            unreadDot = itemView.findViewById(R.id.viewUnreadDot);
        }
    }
}