package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.google.android.material.card.MaterialCardView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class schedule_meeting extends Fragment {
    private MaterialCardView[] petCards;
    private ImageView[] petAvatars;
    private TextView[] petLabels, dayLabels, dayNumbers, appointmentTitles, appointmentSubtitles, appointmentTimes;
    private MaterialCardView[] appointmentCards;
    private LinearLayout[] dayCards, appointmentItems;
    private MaterialCardView allPetsCard;
    private List<PetDto> pets = new ArrayList<>();
    private String selectedPetName, selectedPetId, selectedDate;
    private boolean dateFilterApplied;
    private AppointmentRepository appointmentRepository;

    // Lưu width gốc của title/subtitle để khôi phục sau khi dùng làm empty state
    private int[] originalTitleWidths, originalSubtitleWidths;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_schedule_meeting, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        appointmentRepository = new AppointmentRepository(requireContext());
        selectedDate = today();
        selectedPetId = getArguments() == null ? null : getArguments().getString("pet_id");

        TextView daily = view.findViewById(R.id.tv_tab_daily);
        if (daily != null) {
            daily.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_meeting_to_schedule_care));
        }

        petCards = new MaterialCardView[]{
                view.findViewById(R.id.card_pet_1), view.findViewById(R.id.card_pet_2), view.findViewById(R.id.card_pet_3)};
        petAvatars = new ImageView[]{
                view.findViewById(R.id.img_pet_1), view.findViewById(R.id.img_pet_2), view.findViewById(R.id.img_pet_3)};
        petLabels = new TextView[]{
                view.findViewById(R.id.tv_pet_1), view.findViewById(R.id.tv_pet_2), view.findViewById(R.id.tv_pet_3)};
        dayCards = new LinearLayout[]{
                view.findViewById(R.id.day_mon), view.findViewById(R.id.day_tue), view.findViewById(R.id.day_wed),
                view.findViewById(R.id.day_thu), view.findViewById(R.id.day_fri), view.findViewById(R.id.day_sat)};
        dayLabels = new TextView[]{
                view.findViewById(R.id.tv_day_mon_label), view.findViewById(R.id.tv_day_tue_label),
                view.findViewById(R.id.tv_day_wed_label), view.findViewById(R.id.tv_day_thu_label),
                view.findViewById(R.id.tv_day_fri_label), view.findViewById(R.id.tv_day_sat_label)};
        dayNumbers = new TextView[]{
                view.findViewById(R.id.tv_day_mon_num), view.findViewById(R.id.tv_day_tue_num),
                view.findViewById(R.id.tv_day_wed_num), view.findViewById(R.id.tv_day_thu_num),
                view.findViewById(R.id.tv_day_fri_num), view.findViewById(R.id.tv_day_sat_num)};
        appointmentItems = new LinearLayout[]{
                view.findViewById(R.id.item_task_1), view.findViewById(R.id.item_task_2)};
        appointmentTitles = new TextView[]{
                view.findViewById(R.id.tv_task_1_title), view.findViewById(R.id.tv_task_2_title)};
        appointmentSubtitles = new TextView[]{
                findSubtitle(appointmentTitles[0]), findSubtitle(appointmentTitles[1])};

        appointmentTimes = new TextView[]{
                view.findViewById(R.id.tv_time_1), view.findViewById(R.id.tv_time_2)};
        appointmentCards = new MaterialCardView[]{
                view.findViewById(R.id.card_task_1), view.findViewById(R.id.card_task_2)};

        originalTitleWidths = new int[appointmentTitles.length];
        originalSubtitleWidths = new int[appointmentSubtitles.length];
        for (int i = 0; i < appointmentTitles.length; i++) {
            ViewGroup.LayoutParams t = appointmentTitles[i].getLayoutParams();
            ViewGroup.LayoutParams s = appointmentSubtitles[i] == null ? null : appointmentSubtitles[i].getLayoutParams();
            originalTitleWidths[i] = t == null ? ViewGroup.LayoutParams.WRAP_CONTENT : t.width;
            originalSubtitleWidths[i] = s == null ? ViewGroup.LayoutParams.WRAP_CONTENT : s.width;
        }

        addAllPetsCard(view);
        for (int i = 0; i < petCards.length; i++) {
            final int index = i;
            petCards[i].setOnClickListener(v -> selectPet(index));
        }
        for (int i = 0; i < dayCards.length; i++) {
            final int index = i;
            dayCards[i].setOnClickListener(v -> selectDate(index));
        }
        renderDates(view);
        loadPets();
    }

    /** Lấy TextView phụ (view con thứ 2) nằm cùng khối với tiêu đề; trả về null nếu không có. */
    @Nullable
    private TextView findSubtitle(TextView title) {
        if (title == null || !(title.getParent() instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) title.getParent();
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child != title && child instanceof TextView) return (TextView) child;
        }
        return null;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void addAllPetsCard(View view) {
        LinearLayout container = view.findViewById(R.id.layout_pets);
        if (container == null) return;

        allPetsCard = new MaterialCardView(requireContext());
        allPetsCard.setRadius(dp(24));
        allPetsCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));

        TextView label = new TextView(requireContext());
        label.setText("All");
        label.setGravity(Gravity.CENTER);
        label.setTextSize(14);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_primary));
        label.setPadding(dp(28), 0, dp(28), 0);
        allPetsCard.addView(label, new ViewGroup.LayoutParams(-2, -1));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
        params.setMargins(0, 0, dp(12), 0);
        container.addView(allPetsCard, 0, params);
        allPetsCard.setOnClickListener(v -> selectAllPets());
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
    }

    private String dateAt(int offset) {
        Calendar date = Calendar.getInstance();
        date.add(Calendar.DAY_OF_YEAR, offset);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.getTime());
    }

    private void renderDates(View view) {
        TextView title = view.findViewById(R.id.tv_schedule_title);
        if (title != null) {
            title.setText("My Schedule");
        }

        TextView tvMonthYear = view.findViewById(R.id.tv_month_year);
        if (tvMonthYear != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("MMMM yyyy", Locale.US);
            tvMonthYear.setText(sdf.format(new java.util.Date()));
        }

        for (int i = 0; i < dayCards.length; i++) {
            Calendar date = Calendar.getInstance();
            date.add(Calendar.DAY_OF_YEAR, i);
            dayLabels[i].setText(new SimpleDateFormat("EEE", Locale.US).format(date.getTime()));
            dayNumbers[i].setText(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
            boolean selected = dateAt(i).equals(selectedDate);
            dayCards[i].setBackgroundResource(selected ? R.drawable.bg_calendar_active : R.drawable.bg_calendar_inactive);
            dayLabels[i].setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.white : R.color.txt_secondary));
            dayNumbers[i].setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.white : R.color.txt_primary));
        }
    }

    private void selectDate(int index) {
        dateFilterApplied = true;
        selectedDate = dateAt(index);
        renderDates(requireView());
        renderAppointments();
    }

    private void loadPets() {
        new PetRepository(requireContext()).list(result -> {
            if (!isAdded() || !result.isSuccess() || result.getData() == null) return;
            pets = result.getData();
            for (int i = 0; i < petCards.length; i++) {
                boolean visible = i < pets.size();
                petCards[i].setVisibility(visible ? View.VISIBLE : View.GONE);
                if (visible) {
                    PetDto pet = pets.get(i);
                    petLabels[i].setText(pet.name);
                    ImageUtils.loadAvatar(this, petAvatars[i], pet.avatar_url);
                }
            }
            if (selectedPetId != null) {
                for (int i = 0; i < pets.size(); i++) {
                    if (selectedPetId.equals(pets.get(i).id)) {
                        selectPet(i);
                        return;
                    }
                }
            }
            if (pets.isEmpty()) selectAllPets();
            else selectPet(0);
        });
    }

    private void selectPet(int index) {
        if (index < 0 || index >= pets.size()) return;
        selectedPetId = pets.get(index).id;
        selectedPetName = pets.get(index).name;
        stylePets(index);
        renderAppointments();
    }

    private void selectAllPets() {
        selectedPetName = null;
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        allPetsCard.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.brand_primary));
        allPetsCard.setStrokeWidth(4);
        for (MaterialCardView card : petCards) {
            card.setStrokeColor(muted);
            card.setStrokeWidth(2);
        }
        renderAppointments();
    }

    private void stylePets(int selected) {
        int primary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        allPetsCard.setStrokeColor(muted);
        allPetsCard.setStrokeWidth(2);
        for (int i = 0; i < petCards.length; i++) {
            petCards[i].setStrokeColor(i == selected ? primary : muted);
            petCards[i].setStrokeWidth(i == selected ? 4 : 2);
        }
    }

    private void setWidth(View v, int width) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null) {
            lp.width = width;
            v.setLayoutParams(lp);
        }
    }

    private void setCardMarginStart(int i, int marginPx) {
        ViewGroup.LayoutParams lp = appointmentCards[i].getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).setMarginStart(marginPx);
            appointmentCards[i].setLayoutParams(lp);
        }
    }

    /** Khôi phục style bình thường cho item i (item 0 có thể vừa dùng làm empty state). */
    private void resetItemStyle(int i) {
        appointmentTimes[i].setVisibility(View.VISIBLE);
        setCardMarginStart(i, dp(16));
        appointmentTitles[i].setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        appointmentTitles[i].setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        setWidth(appointmentTitles[i], originalTitleWidths[i]);

        if (appointmentSubtitles[i] != null) {
            appointmentSubtitles[i].setVisibility(View.VISIBLE);
            appointmentSubtitles[i].setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            appointmentSubtitles[i].setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            setWidth(appointmentSubtitles[i], originalSubtitleWidths[i]);
        }
    }

    /** Trạng thái rỗng: ẩn cột giờ + margin, ẩn subtitle, căn giữa chữ trong card. */
    private void showEmptyState(String message) {
        appointmentItems[0].setVisibility(View.VISIBLE);
        appointmentTimes[0].setText("");
        appointmentTimes[0].setVisibility(View.GONE);

        // Đặt margin của card về 0dp tương tự schedule_care
        setCardMarginStart(0, 0);

        appointmentTitles[0].setText(message);
        appointmentTitles[0].setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);

        try {
            android.graphics.Typeface font = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.figtree);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && font != null) {
                appointmentTitles[0].setTypeface(android.graphics.Typeface.create(font, 500, false));
            } else if (font != null) {
                appointmentTitles[0].setTypeface(font, android.graphics.Typeface.NORMAL);
            }
        } catch (Exception ignored) {}

        appointmentTitles[0].setGravity(Gravity.CENTER);
        appointmentTitles[0].setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        setWidth(appointmentTitles[0], ViewGroup.LayoutParams.MATCH_PARENT);

        if (appointmentSubtitles[0] != null) {
            appointmentSubtitles[0].setText("");
            appointmentSubtitles[0].setVisibility(View.GONE);
        }
    }

    private int appointmentGeneration;

    private void renderAppointments() {
        final int generation = ++appointmentGeneration;
        appointmentRepository.listAppointments("upcoming", selectedPetId, result -> {
            if (getView() == null || generation != appointmentGeneration) return;
            if (result.getData() == null) showEmptyState("Unable to load appointments");
            else renderAppointments(result.getData());
        });
    }

    private void renderAppointments(List<AppointmentDto> bookings) {
        List<AppointmentDto> appointments = new ArrayList<>();

        for (AppointmentDto appointment : bookings) {
            if (selectedDate != null && selectedDate.equals(appointment.appointment_date)) {
                appointments.add(appointment);
            }
        }

        for (LinearLayout item : appointmentItems) item.setVisibility(View.GONE);

        if (appointments.isEmpty()) {
            showEmptyState("No appointments scheduled");
            return;
        }

        for (int i = 0; i < appointments.size() && i < appointmentItems.length; i++) {
            AppointmentDto a = appointments.get(i);
            appointmentItems[i].setVisibility(View.VISIBLE);

            resetItemStyle(i);
            appointmentTimes[i].setText(formatTime(a.appointment_time));

            if (appointmentSubtitles[i] != null) {
                appointmentTitles[i].setText(a.getServiceName());
                appointmentSubtitles[i].setText(a.clinic_name);
            } else {
                appointmentTitles[i].setText(a.getServiceName() + "\n" + a.clinic_name);
            }
        }
    }

    private String formatDate(String value) {
        try {
            return new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
                    .format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }

    private String formatTime(String value) {
        try {
            return new SimpleDateFormat("h:mm a", Locale.US)
                    .format(new SimpleDateFormat("HH:mm", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }
}