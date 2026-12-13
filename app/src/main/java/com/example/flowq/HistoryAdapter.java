package com.example.flowq;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder> {

    private ArrayList<HistoryActivity.QueueHistory> historyList;

    public HistoryAdapter() {
        historyList = new ArrayList<>();
    }

    // Update history records
    public void setData(ArrayList<HistoryActivity.QueueHistory> newList) {
        historyList = new ArrayList<>(newList);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);

        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull HistoryViewHolder holder, int position) {

        HistoryActivity.QueueHistory item = historyList.get(position);

        // Shop name
        holder.txtShopName.setText(
                item.shopName != null ? item.shopName : "Unknown Shop"
        );

        // Queue name
        holder.txtQueueName.setText(
                item.queueName != null ? item.queueName : "Queue"
        );

        // Token number
        holder.txtTokenNumber.setText(
                item.tokenNumber != null ? item.tokenNumber : "--"
        );

        // Queue status
        String status = item.status != null
                ? item.status.trim()
                : "Unknown";

        holder.txtStatus.setText(status);

        // Status badge colors
        if (status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed")) {

            setStatusStyle(
                    holder.txtStatus,
                    "#DDF7EF",
                    "#119B80"
            );

        } else if (status.equalsIgnoreCase("Cancelled")) {

            setStatusStyle(
                    holder.txtStatus,
                    "#FFE8E8",
                    "#D94A4A"
            );

        } else if (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Active")
                || status.equalsIgnoreCase("Pending")) {

            setStatusStyle(
                    holder.txtStatus,
                    "#FFF2D9",
                    "#B7791F"
            );

        } else {

            setStatusStyle(
                    holder.txtStatus,
                    "#E9EEF2",
                    "#718795"
            );
        }

        // Date formatting
        if (item.createdAt > 0) {

            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()
                    );

            holder.txtDate.setText(
                    formatter.format(new Date(item.createdAt))
            );

        } else {

            holder.txtDate.setText("Date unavailable");
        }
    }

    private void setStatusStyle(
            TextView textView,
            String backgroundColor,
            String textColor) {

        textView.setBackgroundTintList(
                ColorStateList.valueOf(
                        Color.parseColor(backgroundColor)
                )
        );

        textView.setTextColor(
                Color.parseColor(textColor)
        );
    }

    @Override
    public int getItemCount() {
        return historyList.size();
    }

    // ViewHolder
    public static class HistoryViewHolder
            extends RecyclerView.ViewHolder {

        TextView txtShopName;
        TextView txtQueueName;
        TextView txtStatus;
        TextView txtTokenNumber;
        TextView txtDate;

        public HistoryViewHolder(@NonNull View itemView) {
            super(itemView);

            txtShopName = itemView.findViewById(R.id.txtShopName);
            txtQueueName = itemView.findViewById(R.id.txtQueueName);
            txtStatus = itemView.findViewById(R.id.txtStatus);
            txtTokenNumber = itemView.findViewById(R.id.txtTokenNumber);
            txtDate = itemView.findViewById(R.id.txtDate);
        }
    }
}