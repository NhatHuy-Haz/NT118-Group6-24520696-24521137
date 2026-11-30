package com.example.nt118_group6_24520696_24521137;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;
import android.widget.TextView;
import android.view.LayoutInflater;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.core.app.ActivityScenario;
import androidx.navigation.fragment.NavHostFragment;
import androidx.fragment.app.Fragment;
import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;

public class BookingChipDeviceCheck {
    @Test public void rendersAndSelectsBothPets() throws Exception {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        PetDto[] pets = {new PetDto(), new PetDto()};
        String[] paths = {"68236050-cf8f-455b-801b-3298f2ab383c.jpg", "ca9893bd-066a-4aba-93cb-ce906fe28aaa.jpg"};
        for(int i=0;i<2;i++) {
            pets[i].id="fixture-"+i; pets[i].name="Pet "+i;
            pets[i].avatar_url="http://127.0.0.1:18765/uploads/pets/"+paths[i];
        }
        try(ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> {
                NavHostFragment host=(NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                host.getNavController().navigate(R.id.booking);
            });
            Thread.sleep(2000);
            AtomicReference<booking> fragment=new AtomicReference<>();
            scenario.onActivity(a -> {
                NavHostFragment host=(NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                booking screen=(booking)host.getChildFragmentManager().getPrimaryNavigationFragment();
                fragment.set(screen);
                RecyclerView list=screen.requireView().findViewById(R.id.rv_pets);
                ((HomePetAdapter)list.getAdapter()).setData(Arrays.asList(pets),null);
            });
            for(int i=0;i<2;i++) {
                final int index=i;
                AtomicReference<Bitmap> image=new AtomicReference<>();
                for(int attempt=0;attempt<40 && image.get()==null;attempt++){
                    Thread.sleep(150);
                    scenario.onActivity(a -> {
                        RecyclerView list=fragment.get().requireView().findViewById(R.id.rv_pets);
                        RecyclerView.ViewHolder holder=list.findViewHolderForAdapterPosition(index);
                        if(holder==null)return;
                        View row=holder.itemView;
                        assertEquals(pets[index].name,((TextView)row.findViewById(R.id.tv_pet_name)).getText().toString());
                        ImageView avatar=row.findViewById(R.id.img_pet_avatar);
                        if(avatar.getDrawable() instanceof BitmapDrawable)
                            image.set(((BitmapDrawable)avatar.getDrawable()).getBitmap());
                    });
                }
                assertNotNull(image.get());
                Bitmap actual=image.get();
                Bitmap expected=Glide.with(ctx).asBitmap().load(pets[i].avatar_url).centerCrop()
                    .submit(actual.getWidth(),actual.getHeight()).get();
                assertTrue(actual.copy(Bitmap.Config.ARGB_8888,false).sameAs(expected.copy(Bitmap.Config.ARGB_8888,false)));
                scenario.onActivity(a -> {
                    RecyclerView list=fragment.get().requireView().findViewById(R.id.rv_pets);
                    list.findViewHolderForAdapterPosition(index).itemView.performClick();
                    try {
                        java.lang.reflect.Field id=booking.class.getDeclaredField("selectedPetId");
                        id.setAccessible(true);
                        assertEquals(pets[index].id,id.get(fragment.get()));
                    } catch(ReflectiveOperationException ex) { throw new AssertionError(ex); }
                });
            }
        }
    }
}
