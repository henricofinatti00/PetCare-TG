package com.example.petcare.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.petcare.R;
import com.example.petcare.model.Animal;
import com.example.petcare.util.FotoUtils;

import java.util.List;

public class AnimalAdapter extends RecyclerView.Adapter<AnimalAdapter.AnimalViewHolder> {

    public interface OnPetAcaoListener {
        void onEditar(int posicao);

        void onExcluir(int posicao);
    }

    private final List<Animal> animais;
    private final OnPetAcaoListener listener;

    public AnimalAdapter(List<Animal> animais, OnPetAcaoListener listener) {
        this.animais = animais;
        this.listener = listener;
    }

    @NonNull
    @Override
    public AnimalViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_animal_card, parent, false);
        return new AnimalViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AnimalViewHolder holder, int position) {
        Animal animal = animais.get(position);

        FotoUtils.mostrar(holder.imgFotoPet, animal.getFotoUri(), R.drawable.ic_pet_placeholder);
        holder.txtNomePet.setText(animal.getNome());
        holder.txtEspecieRaca.setText(animal.getEspecie() + " · " + animal.getRaca());
        holder.txtPorteIdade.setText(animal.getPorte() + " · " + animal.getIdade() + " ano(s)");
        holder.txtTutorPet.setText("Tutor: " + animal.getTutor().getNome());

        if (animal.getDescricao() != null && !animal.getDescricao().trim().isEmpty()) {
            holder.txtDescricaoPet.setVisibility(View.VISIBLE);
            holder.txtDescricaoPet.setText(animal.getDescricao());
        } else {
            holder.txtDescricaoPet.setVisibility(View.GONE);
        }

        holder.btnEditarPet.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) {
                listener.onEditar(pos);
            }
        });

        holder.btnExcluirPet.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) {
                listener.onExcluir(pos);
            }
        });
    }

    @Override
    public int getItemCount() {
        return animais.size();
    }

    static class AnimalViewHolder extends RecyclerView.ViewHolder {
        ImageView imgFotoPet;
        TextView txtNomePet, txtEspecieRaca, txtPorteIdade, txtDescricaoPet, txtTutorPet, btnEditarPet, btnExcluirPet;

        AnimalViewHolder(View itemView) {
            super(itemView);
            imgFotoPet = itemView.findViewById(R.id.imgFotoPetCard);
            txtNomePet = itemView.findViewById(R.id.txtNomePet);
            txtEspecieRaca = itemView.findViewById(R.id.txtEspecieRaca);
            txtPorteIdade = itemView.findViewById(R.id.txtPorteIdade);
            txtDescricaoPet = itemView.findViewById(R.id.txtDescricaoPet);
            txtTutorPet = itemView.findViewById(R.id.txtTutorPet);
            btnEditarPet = itemView.findViewById(R.id.btnEditarPet);
            btnExcluirPet = itemView.findViewById(R.id.btnExcluirPet);
        }
    }
}
