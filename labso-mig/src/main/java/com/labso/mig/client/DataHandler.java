package com.labso.mig.client;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class DataHandler{

    /* 
    Risolve automaticamente "data/peer-measurements" rispetto 
    alla root del progetto
    */ 
    private static final Path MEASUREMENTS_DIR = 
                    Paths.get("data","peer-measurements");

    private Path file;

    public DataHandler(String peerIdentity) {
        try {
            createDirectory();

            String peerFile = peerIdentity.toUpperCase() + ".json";
            Path requestedFile = Paths.get(peerFile);
            fileChecker(requestedFile, peerFile);

            this.file = MEASUREMENTS_DIR.resolve(requestedFile);

            if (Files.exists(file)) {
                try (Reader fileReader = Files.newBufferedReader(file)) {
                    //TO DO
                } 
                catch (Exception e) {
                    //TO DO
                }
            }

        } 
        catch (Exception e) {
            System.err.println(
                "Error while creating or reading measurements: " 
                + e.getMessage()
            );
        }
    }

    /**
     * 
     * @throws IOException </br>
     * 
     * Crea le directory necessarie al funzionamento
     * se queste non esistono già.
     * 
     */
    private void createDirectory() throws IOException{
        if (!Files.exists(MEASUREMENTS_DIR)) {
            Files.createDirectories(MEASUREMENTS_DIR);
        }
    }

    /**
     * 
     * @param requestedFile il path del file da verificare
     * @param fileName  il nome del file da verificare
     * @throws IllegalArgumentException il nome potrebbe non essere corretto
     * </br>
     * Verifica che venga assegnata un'identità plausible al peer
     * e che il path sia assoluto, quindi che non servano
     * ulteriori informazioni per la sua risoluzione. </br>
     * Il controllo viene effettuato anche se l'attribuzione corretta
     * dell'identità è a compito dell'aggregatore.
     * 
     */
    private void fileChecker(Path requestedFile, String fileName) 
                                    throws IllegalArgumentException{
        
        String fileHeader = fileName.substring(0, 4);
        String correctHeader = "PEER_";
        if (requestedFile.isAbsolute()
                || requestedFile.getNameCount() != 1
                || !fileHeader.equals(correctHeader)) {
            throw new IllegalArgumentException(
                    "Please a specify a real Peer node.");
        }
    }

}