package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import com.google.gson.Gson;
import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.body.Registration;

public class InputHandler implements Runnable {

    private Socket socket;
    private DataHandler dataHandler;
    private CountDownLatch initLatch;
    private Gson gson = new Gson();

    public InputHandler(Socket socket, DataHandler dataHandler, CountDownLatch initLatch) {
        this.socket = socket;
        this.dataHandler = dataHandler;
        this.initLatch = initLatch;
    }

    @Override
    public void run() {
        try (Scanner userInput = new Scanner(System.in)) {
            PrintWriter remote = new PrintWriter(this.socket.getOutputStream(), true);
            
            //Inizializzazione del peer e wait fino a inizializzazione completata
            try {
                initializePeer(remote);
                initLatch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            boolean loop = true;
            while (loop) {
                String request = userInput.nextLine();
                String[] requestBody = request.split("\\s+", 3);
                
                if (Thread.interrupted()) {
                    remote.println("quit");
                    break;
                }
                
                switch(requestBody[0]) {
                    case "listdata" -> {
                        handleListdata(remote, requestBody);
                    }
                    case "add" -> {
                        handleAdd(remote, requestBody);
                    }
                    case "quit" -> {
                        remote.println(request);
                        loop = false;
                    }
                    default -> {
                        remote.println(request);
                    }
                }
            }
            System.out.println("Sender closed.");
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
            e.printStackTrace();
        }
    }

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
                dataHandler.listLocalData();
            }
            case "remote" -> {
                remote.println("listdata remote");
            }
            default -> {
                System.out.println(USAGE_ERROR_MSG);
            }
        }
    }

    private void handleAdd(PrintWriter remote, String[] requestBody) {
        final String USAGE_ERROR_MSG = "Incorrect command usage. \n"
                + "Usage: add <resource name> <content>";
        if (requestBody.length < 3) {
            System.err.println(USAGE_ERROR_MSG);
            return;
        }

        String resourceName = requestBody[1];
        String resourceContent = requestBody[2];
        try {
            dataHandler.addMeasurement(resourceName, resourceContent);
        } catch (IOException e) {
            System.err.println("[TO - DO]");
        }
        //[TO - DO] parte di comunicazione con l'aggregatore
    }

    private void initializePeer(PrintWriter remoteWriter) {
        //[TO - DO] ottenere dal peerserver la porta
        Registration reg = new Registration(5001);
        Message regRequest = Message.request(RequestType.PEER_INITIALIZATION, reg);
        remoteWriter.println(regRequest.toJson());
    }

}

