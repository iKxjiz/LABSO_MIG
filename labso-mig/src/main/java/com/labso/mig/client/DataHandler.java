package com.labso.mig.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public class DataHandler{

    private static class LocalMeasurements {
        public Map<String, String> measurements;

        public LocalMeasurements(Map<String, String> data) {
            this.measurements = data;
        }
    }

    /* 
    Risolve automaticamente "data/peer-measurements" rispetto 
    alla root del progetto
    */ 
    private static final Path MEASUREMENTS_DIR = 
                    Paths.get("data","peer-measurements");

    private Path file;
    private Gson gson;
    private LocalMeasurements localMeasurements;

    public DataHandler(String peerIdentity) throws IOException{
        createDirectory();

        String peerFile = peerIdentity.toUpperCase() + ".json";
        Path requestedFile = Paths.get(peerFile);
        fileChecker(requestedFile, peerFile);

        this.file = MEASUREMENTS_DIR.resolve(requestedFile);

        if (!Files.exists(this.file)) {
            Files.createFile(this.file);
        }

        this.gson = new GsonBuilder().setPrettyPrinting().create();

        boolean needsSaving = false;
        try (Reader fileReader = Files.newBufferedReader(this.file)) {
            this.localMeasurements = 
                gson.fromJson(fileReader, LocalMeasurements.class);

            //Gestisce file vuoto o appena creato
            if (this.localMeasurements == null) {
                this.localMeasurements = new LocalMeasurements(new HashMap<>());
                needsSaving = true;
            }
        } 
        catch (Exception e) {
            System.err.println("Error reading JSON for " + peerIdentity + ": " + e.getMessage());
            throw new IOException("Failed to parse measurements file", e);
        }
        if (needsSaving) {
            save();
        }
    }

    /**
     * Probabilmente da migliorare
     * 
     * @throws IOException
     */
    private synchronized void save() throws IOException{
        try (Writer fileWriter = Files.newBufferedWriter(this.file)) {
            gson.toJson(this.localMeasurements, LocalMeasurements.class, fileWriter);
        }
    }


    // -----------------
    // ---- HELPERS ----
    // -----------------

    /**
     * Crea le directory necessarie al funzionamento
     * se queste non esistono già.
     * 
     * @throws IOException
     */
    private void createDirectory() throws IOException{
        if (!Files.exists(MEASUREMENTS_DIR)) {
            Files.createDirectories(MEASUREMENTS_DIR);
        }
    }

    /**
     * Verifica che venga assegnata un'identità plausible al peer
     * e che non rappresenti un path assoluto. </br>
     * Il controllo viene effettuato anche se l'attribuzione corretta
     * dell'identità è a compito dell'aggregatore.
     * 
     * @param requestedFile il path del file da verificare
     * @param fileName  il nome del file da verificare
     * @throws IllegalArgumentException
     */
    private void fileChecker(Path requestedFile, String fileName) 
                                    throws IllegalArgumentException{
        String correctHeader = "PEER_";
        
        if (fileName == null || fileName.length() < correctHeader.length()) {
            throw new IllegalArgumentException("Peer identity is too short.");
        }

        String fileHeader = fileName.substring(0, correctHeader.length());
        
        if (requestedFile.isAbsolute()
                || requestedFile.getNameCount() != 1
                || !fileHeader.equals(correctHeader)) {
            throw new IllegalArgumentException("Please specify a real Peer node.");
        }
    }

}