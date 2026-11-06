package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

import com.google.gson.Gson;
import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.body.Registration;
import com.labso.mig.shared.body.ResourceName;
import com.labso.mig.shared.body.ResourceNames;

/**
 * Thread dedicato alla gestione dell'input utente da console e all'inoltro comandi.
 * Gestisce l'inizializzazione del peer con l'Aggregatore, elabora i comandi utente
 * ed interagisce con il DataHandler locale.
 */
public class InputHandler implements Runnable {

    private PrintWriter remote;
    private DataHandler dataHandler;
    private Gson gson = new Gson();

    private CountDownLatch serverAvailableLatch;
    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    private int peerServerPort;

    /**
     * Costruttore della classe InputHandler.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     * @param dataHandler il gestore dei dati locali del peer.
     */
    public InputHandler(PrintWriter remote, DataHandler dataHandler) {
        this.remote = remote;
        this.dataHandler = dataHandler;
    }

    /**
     * Imposta il latch di sincronizzazione che segnala la disponibilità del server P2P.
     * 
     * @param serverAvailableLatch il CountDownLatch del server P2P.
     */
    public void setServerAvailableLatch(CountDownLatch serverAvailableLatch) {
        this.serverAvailableLatch = serverAvailableLatch;
    }

    /**
     * Imposta il latch di sincronizzazione che segnala l'avvenuta inizializzazione dall'Aggregatore.
     * 
     * @param initLatch il CountDownLatch di inizializzazione.
     */
    public void setInitLatch(CountDownLatch initLatch) {
        this.initLatch = initLatch;
    }

    /**
     * Imposta il latch di sincronizzazione per la conferma della registrazione iniziale delle risorse.
     * 
     * @param firstResourcesLatch il CountDownLatch della prima comunicazione risorse.
     */
    public void setFirstResourcesLatch(CountDownLatch firstResourcesLatch) {
        this.firstResourcesLatch = firstResourcesLatch;
    }

    /**
     * Imposta la porta su cui il server P2P locale è in ascolto.
     * 
     * @param peerServerPort la porta del server P2P.
     */
    public void setPeerServerPort(int peerServerPort) {
        this.peerServerPort = peerServerPort;
    }

    /**
     * Avvia il ciclo di attesa della sincronizzazione iniziale e di lettura dell'input utente.
     * Interpreta i comandi inseriti da terminale (listdata, listpeers, add, download, quit)
     * e ne coordina l'esecuzione.
     */
    @Override
    public void run() {
        try (Scanner userInput = new Scanner(System.in)) {
            
            //Inizializzazione del peer e comunicazione risorse prepopolate
            try {
                serverAvailableLatch.await();
                initializePeer(remote);
                initLatch.await();

                handleFirstComm(remote);
                firstResourcesLatch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            boolean loop = true;
            System.out.print("> ");

            while (loop && userInput.hasNextLine()) {
                String request = userInput.nextLine().stripLeading();
                String[] requestBody = request.split("\\s+", 3);
                
                if (Thread.interrupted()) {
                    handleQuit(remote);
                    break;
                }
                
                switch(requestBody[0]) {
                    case "listdata" -> {
                        handleListdata(remote, requestBody);
                    }
                    case "listpeers" -> {
                        handleListPeers(remote);
                    }
                    case "add" -> {
                        handleAdd(remote, requestBody);
                    }
                    case "quit" -> {
                        handleQuit(remote);
                        loop = false;
                    }
                    case "download" -> {
                        handleDownload(remote, requestBody);
                    }
                    case "" -> {
                    }
                    default -> {
                        remote.println(request);
                    }
                }

                if (loop) {
                    System.out.print("> ");
                }
            }
            System.out.println("Sender closed.");
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
            e.printStackTrace();
        }
    }

    /**
     * Invia all'Aggregatore la richiesta di inizializzazione del peer con la porta P2P locale.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     */
    private void initializePeer(PrintWriter remote) {
        String output = 
            outputWithBody(RequestType.PEER_INITIALIZATION, new Registration(peerServerPort));
        remote.println(output);
    }

    /**
     * Invia all'Aggregatore la richiesta di disconnessione (quit).
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     */
    private void handleQuit(PrintWriter remote) {
        Message quitMessage = Message.request(RequestType.QUIT);
        remote.println(quitMessage.toJson());
    } 

    /**
     * Invia all'Aggregatore l'elenco iniziale delle misurazioni possedute localmente.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     */
    private void handleFirstComm(PrintWriter remote) {
        Set<String> initialMeasurements = this.dataHandler.getLocalMeasurementsSet();
        String output =
                outputWithBody(RequestType.ADD_RESOURCES, new ResourceNames(initialMeasurements));
        remote.println(output);
    }

    /**
     * Gestisce il comando "listdata", stampando le misurazioni locali o
     * richiedendo la lista delle risorse remote all'Aggregatore.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     * @param requestBody gli argomenti del comando inserito dall'utente.
     */
    private void handleListdata(PrintWriter remote, String[] requestBody) {
        final String USAGE_ERROR_MSG = "Incorrect command usage. \n"
                + "Usage: listdata <local|remote>";
        if (requestBody.length < 2) {
            System.out.println(USAGE_ERROR_MSG);
            return;
        }

        String requestType = requestBody[1];
        switch(requestType) {
            case "local" -> {
                System.out.println(dataHandler.listLocalData());
            }
            case "remote" -> {
                Message request = Message.request(RequestType.LIST_DATA);
                remote.println(request.toJson());
            }
            default -> {
                System.out.println(USAGE_ERROR_MSG);
            }
        }
    }

    /**
     * Invia all'Aggregatore la richiesta per elencare i peer attualmente connessi.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     */
    private void handleListPeers(PrintWriter remote) {
        Message request = Message.request(RequestType.LIST_PEERS);
        remote.println(request.toJson());
    }

    /**
     * Gestisce il comando "add", salvando la nuova misurazione nel DataHandler locale
     * e notificando l'Aggregatore dell'aggiunta della risorsa.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     * @param requestBody gli argomenti del comando contenenti nome e contenuto della risorsa.
     * @throws IOException in caso di errore nel salvataggio su file della risorsa.
     */
    private void handleAdd(PrintWriter remote, String[] requestBody) throws IOException {
        final String USAGE_ERROR_MSG = "Incorrect command usage. \n"
                + "Usage: add <resource name> <content>";

        if (requestBody.length < 3 || requestBody[2].isBlank()) {
            System.err.println(USAGE_ERROR_MSG);
            return;
        }

        String resourceName = requestBody[1];
        String resourceContent = requestBody[2];

        if (resourceName.equals(dataHandler.getPendingDownload())) {
            System.err.println("Cannot add or overwrite a resource currently being downloaded.");
            return;
        }

        System.out.println(dataHandler.addMeasurement(resourceName, resourceContent));

        String output = outputWithBody(RequestType.ADD_RESOURCE, new ResourceName(resourceName));
        remote.println(output);
    }

    /**
     * Gestisce il comando "download", verificando i vincoli di download e richiedendo
     * il token di download all'Aggregatore.
     * 
     * @param remote il canale PrintWriter verso l'Aggregatore.
     * @param requestBody gli argomenti del comando contenenti il nome della risorsa richiesta.
     * @throws IOException in caso di errore di comunicazione.
     */
    private void handleDownload(PrintWriter remote, String[] requestBody) throws IOException {  
        if (dataHandler.getPendingDownload() != null) {
            System.out.println("Another download is already in progress.");
            return;
        }
        
        if (requestBody.length != 2 || requestBody[1].isBlank()) {
            System.out.println("Incorrect command usage. \nUsage: download <resource name>");
            return;
        }
        
        String resourceName = requestBody[1];
        
        // Ottimizzazione: se il nodo ha già la risorsa, evitiamo traffico di rete inutile
        if (dataHandler.getLocalMeasurementsSet().contains(resourceName)) {
            System.out.println("This measurement is already possessed locally.");
            return;
        }

        // Traccia la risorsa in attesa di download
        dataHandler.setPendingDownload(resourceName);
        
        // Inoltra la richiesta di download (e del token) all'Aggregatore
        String output = outputWithBody(RequestType.DOWNLOAD_REQUEST, new ResourceName(resourceName));
        remote.println(output);
        System.out.println("Request sent to aggregator, waiting for download token...");
    }


    // --- --- --- ---
    // --- Helpers ---
    // --- --- --- ---
    
    /**
     * Metodo helper che crea e serializza in formato JSON un messaggio con tipo di richiesta e payload.
     * 
     * @param requestType il tipo di richiesta da includere nel messaggio.
     * @param body il payload associato alla richiesta.
     * @return la stringa JSON corrispondente al messaggio.
     */
    private String outputWithBody(RequestType requestType, Object body) {
        Message message = Message.request(requestType, body);
        return message.toJson();
    }
}


