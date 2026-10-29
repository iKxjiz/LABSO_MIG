package com.labso.mig.aggregator;

import java.util.ArrayList;
import java.util.List;

// Registro dei download conclusi, condiviso tra i ClientHandler e la console
public class DownloadLog {
    private final List<DownloadRecord> records = new ArrayList<>();

    // Aggiunge un download concluso
    public synchronized void add (DownloadRecord record){
        records.add(record);
    }

    // Copia dei download registrati, lista vuota se non ce ne sono
    public synchronized List<DownloadRecord> list(){
        return List.copyOf(records);
    }
}