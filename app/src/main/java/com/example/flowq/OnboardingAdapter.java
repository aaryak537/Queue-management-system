package com.example.flowq;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.PageHolder> {

    private final int[] layouts = {
            R.layout.item_onboarding_1,
            R.layout.item_onboarding_2,
            R.layout.item_onboarding_3
    };

    @Override
    public int getItemCount() {
        return layouts.length;
    }

    @NonNull
    @Override
    public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(layouts[viewType], parent, false);

        return new PageHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        // No binding required because each page has its own XML layout.
    }

    @Override
    public int getItemViewType(int position) {
        return position;
    }

    static class PageHolder extends RecyclerView.ViewHolder {

        PageHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
