package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

public class finding_clinic extends Fragment {

    private EditText etSearchClinic;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_finding_clinic, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Ánh xạ ô nhập liệu tìm kiếm
        etSearchClinic = view.findViewById(R.id.et_search_clinic);

        // Bắt sự kiện khi người dùng gõ từ khóa vào thanh tìm kiếm
        if (etSearchClinic != null) {
            etSearchClinic.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String query = s.toString().trim();
                    // Bạn có thể xử lý lọc danh sách phòng khám theo từ khóa 'query' tại đây
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        // Chuyển sang màn hình chi tiết phòng khám khi bấm card
        View.OnClickListener toDetailListener = v ->
                Navigation.findNavController(view).navigate(R.id.action_finding_clinic_to_clinic_detail);

        view.findViewById(R.id.card_clinic_1).setOnClickListener(toDetailListener);
        view.findViewById(R.id.card_clinic_2).setOnClickListener(toDetailListener);
    }
}