package com.example.flowq;

import android.content.Intent;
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

public class HistoryAdapter extends RecyclerView.Adapter<
        HistoryAdapter.HistoryViewHolder> {

    private final ArrayList<HistoryActivity.QueueHistory> historyList =
            new ArrayList<>();

    public void setData(
            ArrayList<HistoryActivity.QueueHistory> newList) {

        historyList.clear();

        if (newList != null) {
            historyList.addAll(newList);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);

        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull HistoryViewHolder holder,
            int position) {

        HistoryActivity.QueueHistory item =
                historyList.get(position);

        String shopName = firstNonEmpty(
                item.shopName,
                item.organizationName,
                "Unknown Shop"
        );

        String queueName = firstNonEmpty(
                item.queueName,
                item.serviceName,
                "Queue"
        );

        String tokenNumber = firstNonEmpty(
                item.tokenNumber,
                "--"
        );

        String status = firstNonEmpty(
                item.status,
                "Unknown"
        );

        holder.txtShopName.setText(shopName);
        holder.txtQueueName.setText(queueName);
        holder.txtTokenNumber.setText(tokenNumber);
        holder.txtStatus.setText(status);

        updateStatusStyle(holder.txtStatus, status);

        long dateValue = item.createdAt > 0
                ? item.createdAt
                : item.timestamp;

        updateDate(holder.txtDate, dateValue);

        holder.itemView.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        if (item.tokenId == null
                                || item.tokenId.trim().isEmpty()) {
                            return;
                        }

                        Intent intent = new Intent(
                                view.getContext(),
                                TokenActivity.class
                        );

                        intent.putExtra("tokenId", item.tokenId);
                        intent.putExtra("queueId", item.queueId);

                        view.getContext().startActivity(intent);
                    }
                }
        );
    }

    private String firstNonEmpty(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }

        return "";
    }

    private void updateStatusStyle(
            TextView textView,
            String status) {

        String background;
        String foreground;

        if (status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed")) {

            background = "#DDF7EF";
            foreground = "#119B80";

        } else if (status.equalsIgnoreCase("Cancelled")) {

            background = "#FFE8E8";
            foreground = "#D94A4A";

        } else if (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Active")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next")) {

            background = "#FFF2D9";
            foreground = "#B7791F";

        } else if (status.equalsIgnoreCase("Serving")) {

            background = "#EDE9FF";
            foreground = "#6138D8";

        } else {

            background = "#E9EEF2";
            foreground = "#718795";
        }

        textView.setBackgroundTintList(
                ColorStateList.valueOf(
                        Color.parseColor(background)
                )
        );

        textView.setTextColor(
                Color.parseColor(foreground)
        );
    }

    private void updateDate(
            TextView textView,
            long timestamp) {

        if (timestamp <= 0) {
            textView.setText("Date unavailable");
            return;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd MMM yyyy, hh:mm a",
                        Locale.getDefault()
                );

        textView.setText(
                formatter.format(new Date(timestamp))
        );
    }

    @Override
    public int getItemCount() {
        return historyList.size();
    }

    public static class HistoryViewHolder
            extends RecyclerView.ViewHolder {

        TextView txtShopName;
        TextView txtQueueName;
        TextView txtStatus;
        TextView txtTokenNumber;
        TextView txtDate;

        public HistoryViewHolder(@NonNull View itemView) {
            super(itemView);

            txtShopName = itemView.findViewById(
                    R.id.txtShopName
            );

            txtQueueName = itemView.findViewById(
                    R.id.txtQueueName
            );

            txtStatus = itemView.findViewById(
                    R.id.txtStatus
            );

            txtTokenNumber = itemView.findViewById(
                    R.id.txtTokenNumber
            );

            txtDate = itemView.findViewById(
                    R.id.txtDate
            );
        }
    }
}