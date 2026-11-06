package com.labso.mig.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public class DataHandler{

    /**
     * Struttura dati interna per la memorizzazione delle misurazioni locali in memoria.
     */
    private static class LocalMeasurements {
        private LinkedHashMap<String, String> measurements;

        public LocalMeasurements(LinkedHashMap<String, String> data) {
            this.measurements = data;
        }

        public Set<String> getKeys() {
            return measurements.keySet();
        }

        public void put(String key, String value) {
            this.measurements.put(key, value);
        }

        public String get(String key) {
           return this.measurements.get(key);
        }

        /**
         * Metodo che restituisce la rappresentazione testuale dell'elenco delle misurazioni.
         * 
         * @return la stringa formattata contenente le chiavi delle misurazioni.
         */
        @Override 
        public String toString() {
            StringBuilder output = new StringBuilder("Measurements: \n");
            for (String key : getKeys()) {
                output.append("- ").append(key).append("\n");
            }
            return output.toString();
        }
    }

    /*
    Risolve automaticamente "data/peer-measurements" rispetto 
    alla root del progetto
    */
    private static final Path MEASUREMENTS_DIR = 
                    Paths.get("data","client");

    private Path file;
    private Gson gson;
    private LocalMeasurements localMeasurements;

    private final ReentrantReadWriteLock RW_LOCK = new ReentrantReadWriteLock();
    private final Lock READ_LOCK = RW_LOCK.readLock();
    private final Lock WRITE_LOCK = RW_LOCK.writeLock();

    private volatile boolean isInitialized;

    // Variabile di stato che memorizza temporaneamente il nome della risorsa in fase di richiesta
    private volatile String pendingDownload = null;

    /**
     * Metodo che permette di impostare il nome della risorsa attualmente in fase di download.
     * 
     * @param resourceName il nome della risorsa richiesta.
     */
    public void setPendingDownload(String resourceName) {
        this.pendingDownload = resourceName;
    }

    /**
     * Metodo che restituisce il nome della risorsa attualmente in fase di download.
     * 
     * @return il nome della risorsa in download, oppure null se non vi sono download attivi.
     */
    public String getPendingDownload() {
        return this.pendingDownload;
    }

    /**
     * Costruttore della classe DataHandler.
     * Inizializza lo stato del gestore dati come non inizializzato.
     */
    public DataHandler() {
        this.isInitialized = false;
    }

    /**
     * Metodo che si occupa di inizializzare il gestore dati associando il file JSON
     * corrispondente all'identità del peer, caricando i dati esistenti o creandone uno vuoto.
     * 
     * @param peerIdentity l'identità assegnata al peer.
     * @throws IOException in caso di errore durante la creazione o la lettura del file.
     */
    public void initialize(String peerIdentity) throws IOException{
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
                this.localMeasurements = new LocalMeasurements(new LinkedHashMap<>());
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
        this.isInitialized = true;
    }

    /**
     * Metodo che permette di ottenere il set di misurazioni
     * possedute dal nodo. </br> Il metodo permette la lettura da
     * parte di molteplici thread lettori, oppure da un singolo 
     * thread scrittore, seguendo le regole del ReentrantRWLock.
     * 
     * @return il suddetto Set di chiavi (misurazioni).
     */
    public Set<String> getLocalMeasurementsSet() {
        READ_LOCK.lock();
        try {
            Set<String> keySet = Set.copyOf(this.localMeasurements.getKeys());
            return keySet;
        } finally {
            READ_LOCK.unlock();
        }
    }

    /**
     * Metodo che permette di ottenere le misurazioni possedute
     * dal nodo sotto forma testuale, risponde alle esigenze del
     * comando "listdata local" del nodo. </br> Il metodo permette
     * la lettura da parte di molteplici lettori, oppure da un singolo
     * thread scrittore, seguendo le regole del ReentrantRWLock.
     * 
     * @return la stringa delle misurazioni già formattata.
     */
    public String listLocalData() {
        READ_LOCK.lock();
        try {
            return this.localMeasurements.toString();
        } finally {
            READ_LOCK.unlock();
        }
    }

    /**
     * Metodo che si occupa di aggiornare la mappa locale di
     * misurazioni del nodo e di salvarle su disco. Il metodo permette
     * la scrittura da parte di un singolo thread per volta,
     * seguendo le regole del ReentrantRWLock.
     * 
     * @param key Il nome della misurazione
     * @param measurement Il valore della misurazione
     * @throws IOException
     * @return Il messaggio di avvenuta scrittura del file se non ci sono
     * eccezioni.
     */
    public String addMeasurement(String key, String measurement) throws IOException {
        WRITE_LOCK.lock();
        try {   
            this.localMeasurements.put(key, measurement);
            return save(); // niente deadlock perché è reentrant
        } finally {
            WRITE_LOCK.unlock();
        }
    }


    /**
     * Metodo che permette di salvare la mappa di misurazioni
     * su file [nome_peer].json. Il metodo permette la scrittura
     * da parte di un singolo thread per volta, seguendo le regole del ReentrantRWLock.
     * 
     * @return il messaggio di avvenuta scrittura del file.
     * @throws IOException in caso di errore nella scrittura su file.
     */
    private String save() throws IOException{
        WRITE_LOCK.lock();
        try (Writer fileWriter = Files.newBufferedWriter(this.file)) {
            gson.toJson(this.localMeasurements, LocalMeasurements.class, fileWriter);
            return "Resource(s) successfully saved locally";
        } finally { 
            WRITE_LOCK.unlock();
        }
    }

    /**
     * Metodo che permette di verificare se il gestore dati è stato inizializzato.
     * 
     * @return true se il DataHandler è inizializzato, false altrimenti.
     */
    public boolean isInitialized() {
        return this.isInitialized;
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

    /**
     * Recupera il contenuto di una specifica misurazione in modo thread-safe.
     * Il metodo permette la lettura da parte di molteplici lettori,
     * seguendo le regole del ReentrantRWLock.
     * 
     * @param key il nome della misurazione da recuperare.
     * @return il valore della misurazione associata, oppure null se non presente.
     */
    public String getMeasurement(String key) {
        READ_LOCK.lock();
        try {
            return this.localMeasurements.get(key);
        } finally {
            READ_LOCK.unlock();
        }
    }

}