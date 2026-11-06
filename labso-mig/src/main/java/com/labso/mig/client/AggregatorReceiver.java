package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.Status;
import com.labso.mig.shared.body.AssignedId;
import com.labso.mig.shared.body.DownloadSource;
import com.labso.mig.shared.body.ErrorBody;
import com.labso.mig.shared.body.PeerAddress;
import com.labso.mig.shared.body.PeerList;
import com.labso.mig.shared.body.RemoteResources;

/**
 * Thread dedicato alla ricezione e gestione asincrona dei messaggi inviati dall'Aggregatore.
 * Interpreta le risposte del protocollo, coordina le sincronizzazioni tramite latch
 * ed orchestra le operazioni di download P2P.
 */
public class AggregatorReceiver implements Runnable {

    private Socket socket;
    private Thread sender;
    private DataHandler dataHandler;
    private PrintWriter out;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    /**
     * Costruttore della classe AggregatorReceiver.
     * 
     * @param s il socket connesso all'Aggregatore.
     * @param sender il thread di input (InputHandler) da interrompere alla chiusura.
     * @param dataHandler il gestore delle misurazioni locali.
     */
    public AggregatorReceiver(Socket s, Thread sender, DataHandler dataHandler) {
        this.socket = s;
        this.sender = sender;
        this.dataHandler = dataHandler;
    }

    /**
     * Imposta il latch di sincronizzazione per notificare l'avvenuta inizializzazione del peer.
     * 
     * @param initLatch il CountDownLatch di inizializzazione.
     */
    public void setInitLatch(CountDownLatch initLatch) {
        this.initLatch = initLatch;
    }
    
    /**
     * Imposta il latch di sincronizzazione per notificare l'esito della prima comunicazione risorse.
     * 
     * @param firstResourcesLatch il CountDownLatch per le risorse iniziali.
     */
    public void setFirstResourcesLatch(CountDownLatch firstResourcesLatch) {
        this.firstResourcesLatch = firstResourcesLatch;
    }

    /**
     * Imposta il canale di invio messaggi verso l'Aggregatore.
     * 
     * @param out il PrintWriter verso l'Aggregatore.
     */
    public void setAggregatorOut(PrintWriter out) {
        this.out = out;
    }

    /**
     * Avvia il ciclo continuo di ricezione dei messaggi provenienti dall'Aggregatore,
     * smistando ogni messaggio al metodo helper corrispondente in base al RequestType.
     */
    @Override
    public void run() {
        try (Scanner from = new Scanner(this.socket.getInputStream())) {
            boolean running = true;
            while (running && from.hasNextLine()) {
                String response = from.nextLine();
                Message responseMessage = Message.fromJson(response);
                
                switch (responseMessage.getRequestType()) {
                    case null -> {
                        handleError(responseMessage);
                    }
                    case PEER_INITIALIZATION -> {
                        handlePeerInitialization(responseMessage);
                    }
                    case ADD_RESOURCES -> {
                        handleAddResources(responseMessage);
                    }
                    case ADD_RESOURCE -> {
                        handleAddResource(responseMessage);
                    }
                    case LIST_DATA -> {
                        handleListData(responseMessage);
                    }
                    case LIST_PEERS -> {
                        handleListPeersResponse(responseMessage);
                    }
                    case DOWNLOAD_REQUEST -> {
                        handleDownloadRequestResponse(responseMessage);
                    }
                    case DOWNLOAD_FAILED -> {
                        handleDownloadFailedResponse(responseMessage);
                    }
                    case DOWNLOAD_DONE -> {
                        handleDownloadDone(responseMessage);
                    }
                    case QUIT -> {
                        running = handleQuit(responseMessage);
                    }
                    default -> {
                    }
                }
            }
        } catch (IOException e) {
            printAsyncError("IOException caught: " + e);
            e.printStackTrace();
        } finally {
            this.sender.interrupt();
            printAsync("Receiver closed.");
        }
    }

    /**
     * Gestisce la notifica di rilascio del token di download e resetta lo stato di download pendente.
     * 
     * @param responseMessage il messaggio ricevuto dall'Aggregatore.
     */
    private void handleDownloadDone(Message responseMessage) {
        // Sblocca sempre il download locale, indipendentemente dall'esito
        dataHandler.setPendingDownload(null);
        if (responseMessage.getStatus() == Status.OK) {
            printAsync("Token released. Download completed.");
        } else if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            printAsyncError("Error releasing token on Aggregator: " + errorMsg);
        }
    }

    /**
     * Gestisce la risposta di conferma disconnessione inviata dall'Aggregatore.
     * 
     * @param responseMessage il messaggio ricevuto dall'Aggregatore.
     * @return false se la disconnessione è confermata, true altrimenti.
     */
    private boolean handleQuit(Message responseMessage) {
        if (responseMessage.getStatus() == Status.OK){
            printAsync("Disconnection confirmed by the Aggregator. Shutting down...");
            return false;
        }
        return true;
    }

    /**
     * Gestisce e visualizza i messaggi di errore o con tipo richiesta non valido.
     * 
     * @param responseMessage il messaggio di errore ricevuto.
     */
    private void handleError(Message responseMessage) {
        if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            printAsyncError(errorMsg);
        } else {
            printAsyncError("Received message with unknown or missing request type");
        }
    }

    /**
     * Gestisce l'esito dell'inizializzazione del peer inizializzando il DataHandler locale
     * e sbloccando il latch di inizializzazione.
     * 
     * @param responseMessage il messaggio contenente l'ID assegnato al peer.
     * @throws IOException in caso di errore nell'inizializzazione o messaggio di errore ricevuto.
     */
    private void handlePeerInitialization(Message responseMessage) throws IOException{
        if (responseMessage.getStatus() == Status.OK) {
            AssignedId assignedId = responseMessage.getBody(AssignedId.class);
            String peerId = assignedId.peerId();
            dataHandler.initialize(peerId);
            initLatch.countDown();
        } else if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            throw new IOException(errorMsg);
        }
    }

    /**
     * Gestisce l'esito dell'invio iniziale delle risorse locali, sbloccando il relativo latch.
     * 
     * @param responseMessage il messaggio di risposta dell'Aggregatore.
     * @throws IOException in caso di stato di errore nella risposta.
     */
    private void handleAddResources(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            firstResourcesLatch.countDown();
        } else if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            throw new IOException(errorMsg);
        }
    }

    /**
     * Gestisce la risposta all'aggiunta di una singola risorsa comunicata all'Aggregatore.
     * 
     * @param responseMessage il messaggio contenente l'esito dell'operazione.
     * @throws IOException in caso di errore durante la gestione della risposta.
     */
    private void handleAddResource(Message responseMessage) throws IOException {
        final String MSG_OK = "Resource added to both Aggregator and Peer successfully";
        final String MSG_ALRP = "Resource was already present in the Aggregator," +
                                "locally overwritten successfully";

        switch (responseMessage.getStatus()) {
            case OK -> {
                printAsync(MSG_OK);
            }
            case ALREADY_PRESENT -> {
                printAsync(MSG_ALRP);
            }
            case ERROR -> {
                String errorMsg = responseMessage.getBody(ErrorBody.class).message();
                printAsyncError(errorMsg);
            }
            default -> {
            }
        }
    }

    /**
     * Gestisce la risposta al comando di visualizzazione delle risorse remote,
     * formattando l'elenco delle risorse e dei rispettivi peer possessori.
     * 
     * @param responseMessage il messaggio contenente la mappa delle risorse remote.
     * @throws IOException in caso di errore nella lettura del corpo del messaggio.
     */
    private void handleListData(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            RemoteResources remoteResources = 
                        responseMessage.getBody(RemoteResources.class);
            Map<String, List<String>> remoteResMap = remoteResources.resources();

            StringBuilder output = new StringBuilder("Resources \n");
            for (String resource: remoteResMap.keySet()) {
                output.append("- ").append(resource).append(": ");
                List<String> peersList = remoteResMap.get(resource);
                for (String peer: peersList) {
                    output.append(peer).append(", ");
                }
                output.append("\n");
            }

            printAsync(output.toString());
        }
    }

    /**
     * Gestisce la risposta al comando di elenco peer, visualizzando l'elenco dei peer connessi.
     * 
     * @param responseMessage il messaggio contenente la lista dei nodi peer attivi.
     */
    private void handleListPeersResponse(Message responseMessage) {
        if (responseMessage.getStatus() == Status.OK) {
            PeerList peerListBody = responseMessage.getBody(PeerList.class);
            List<PeerAddress> peers = peerListBody.peers();
            
            if (peers.isEmpty()) {
                printAsync("No other peers connected to the network.");
            } else {
                StringBuilder output = new StringBuilder("Connected peers:\n");
                for (PeerAddress peer : peers) {
                    output.append("- ").append(peer.id())
                        .append(" (IP: ").append(peer.ip())
                        .append(", Port: ").append(peer.port()).append(")\n");
                }
                printAsync(output.toString());
            }
        } else {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            printAsyncError("Error while requesting the peer list: " + errorMsg);
        }
    }

    /**
     * Gestisce la risposta dell'Aggregatore alla richiesta di download di una risorsa,
     * avviando il download P2P se autorizzato con token.
     * 
     * @param responseMessage il messaggio contenente le coordinate del peer possessore e il token.
     * @throws IOException in caso di errore di I/O.
     */
    private void handleDownloadRequestResponse(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            // L'Aggregatore ci ha fornito il token e il peer target
            DownloadSource source = responseMessage.getBody(DownloadSource.class);
            printAsync("Token received. Connecting to " + source.peer().id() + "...");
            
            // Tentiamo il download P2P
            executeP2PDownload(source, responseMessage);
            
        } else if (responseMessage.getStatus() == Status.NOT_AVAILABLE) {
            printAsync("Download cancelled: no available peer has this resource.");
            dataHandler.setPendingDownload(null);
        } else {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            printAsyncError("Download request error: " + errorMsg);
            dataHandler.setPendingDownload(null); // Reset, ripartenza pulita
        }
    }

    /**
     * Esegue la connessione P2P verso il peer possessore per scaricare la risorsa richiesta,
     * salvandola localmente e notificando l'Aggregatore del risultato.
     * 
     * @param source informazioni sull'indirizzo e la porta del peer target.
     * @param originalMessage il messaggio originale di risposta con il token.
     */
    private void executeP2PDownload(DownloadSource source, Message originalMessage) {
        String targetIp = source.peer().ip();
        int targetPort = source.peer().port();
        
        // Recuperiamo il nome della risorsa richiesta dalla variabile condivisa
        String resourceName = dataHandler.getPendingDownload();
        if (resourceName == null) {
            printAsyncError("No pending download.");
            return;
        }

        try (
            // Connessione P2P Diretta
            Socket p2pSocket = new Socket(targetIp, targetPort);
            Scanner p2pIn = new Scanner(p2pSocket.getInputStream());
            PrintWriter p2pOut = new PrintWriter(p2pSocket.getOutputStream(), true)
        ) {
            p2pSocket.setSoTimeout(5000);
            printAsync("Connected to " + source.peer().id() + ". Requesting data...");
            
            // Inviamo la richiesta al peer (il nome della risorsa)
            p2pOut.println(resourceName);
            
            if (p2pIn.hasNextLine()) {
                String downloadedContent = p2pIn.nextLine();
                
                // Una riga vuota non è una rilevazione valida: la trattiamo come download fallito
                if (downloadedContent.isBlank()) {
                    throw new IOException("The peer sent no data.");
                }

                // Salvataggio Locale
                dataHandler.addMeasurement(resourceName, downloadedContent);
                printAsync("Resource downloaded and saved successfully.");

                // Rilascio del Token (Successo)
                sendToAggregator(Message.request(RequestType.DOWNLOAD_DONE));
            } else {
                throw new IOException("The peer sent no data.");
            }

        } catch (IOException e) {
            printAsyncError("P2P error with " + source.peer().id() + ": " + e.getMessage());
            // Gestione del Fallimento (Fallback)
            printAsync("Notifying the Aggregator of the failure to try another peer...");
            sendToAggregator(Message.request(RequestType.DOWNLOAD_FAILED));
        }
    }
    
    // Metodo di utilità per inviare messaggi all'Aggregatore da questo thread
    /**
     * Metodo di utilità che serializza ed invia un messaggio all'Aggregatore.
     * 
     * @param message il messaggio da trasmettere.
     */
    private void sendToAggregator(Message message) {
        out.println(message.toJson());
    }

    /**
     * Gestisce l'assegnazione di un nodo alternativo da parte dell'Aggregatore
     * in seguito a un fallimento del download P2P.
     * 
     * @param responseMessage il messaggio contenente il nuovo nodo sorgente.
     * @throws IOException in caso di errore durante il retry del download.
     */
    private void handleDownloadFailedResponse(Message responseMessage) throws IOException {
        // Se arriviamo qui, significa che avevamo inviato un DOWNLOAD_FAILED e l'Aggregatore
        // ci ha proposto un *nuovo* nodo. La struttura della risposta è la stessa di DOWNLOAD_REQUEST.
        printAsync("Received an alternative peer from the Aggregator, retrying...");
        handleDownloadRequestResponse(responseMessage);
    }

    // ---- Helpers ----
    /**
     * Metodo helper per stampare messaggi informativi asincroni preservando il prompt.
     * 
     * @param message il messaggio da visualizzare.
     */
    private void printAsync(String message) {
        System.out.println("\n" + message);
        System.out.print("> ");
    }
    
    /**
     * Metodo helper per stampare messaggi di errore asincroni preservando il prompt.
     * 
     * @param message il messaggio di errore da visualizzare su standard error.
     */
    private void printAsyncError(String message) {
        System.err.println("\n" + message);
        System.out.print("> ");
    }
}