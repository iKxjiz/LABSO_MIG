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

public class AggregatorReceiver implements Runnable {

    private Socket socket;
    private Thread sender;
    private DataHandler dataHandler;
    private PrintWriter out;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    public AggregatorReceiver(Socket s, Thread sender, DataHandler dataHandler) {
        this.socket = s;
        this.sender = sender;
        this.dataHandler = dataHandler;
    }

    public void setInitLatch(CountDownLatch initLatch) {
        this.initLatch = initLatch;
    }
    
    public void setFirstResourcesLatch(CountDownLatch firstResourcesLatch) {
        this.firstResourcesLatch = firstResourcesLatch;
    }

    public void setAggregatorOut(PrintWriter out) {
        this.out = out;
    }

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

    private boolean handleQuit(Message responseMessage) {
        if (responseMessage.getStatus() == Status.OK){
            printAsync("Disconnection confirmed by the Aggregator. Shutting down...");
            return false;
        }
        return true;
    }

    private void handleError(Message responseMessage) {
        if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            printAsyncError(errorMsg);
        } else {
            printAsyncError("Received message with unknown or missing request type");
        }
    }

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

    private void handleAddResources(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            firstResourcesLatch.countDown();
        } else if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            throw new IOException(errorMsg);
        }
    }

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
    private void sendToAggregator(Message message) {
        out.println(message.toJson());
    }

    private void handleDownloadFailedResponse(Message responseMessage) throws IOException {
        // Se arriviamo qui, significa che avevamo inviato un DOWNLOAD_FAILED e l'Aggregatore
        // ci ha proposto un *nuovo* nodo. La struttura della risposta è la stessa di DOWNLOAD_REQUEST.
        printAsync("Received an alternative peer from the Aggregator, retrying...");
        handleDownloadRequestResponse(responseMessage);
    }

    // ---- Helpers ----
    private void printAsync(String message) {
        System.out.println("\n" + message);
        System.out.print("> ");
    }
    
    private void printAsyncError(String message) {
        System.err.println("\n" + message);
        System.out.print("> ");
    }
}