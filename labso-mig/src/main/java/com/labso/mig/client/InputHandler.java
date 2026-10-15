package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class InputHandler implements Runnable {

    Socket socket;
    DataHandler dataHandler;

    public InputHandler(Socket socket, DataHandler dataHandler) {
        this.socket = socket;
        this.dataHandler = dataHandler;
    }

    @Override
    public void run() {
        Scanner userInput = new Scanner(System.in);

        try {
            PrintWriter remote = new PrintWriter(this.socket.getOutputStream(), true);
            
            boolean loop = true;
            while (loop) {
                String request = userInput.nextLine();
                String[] requestBody = request.split("\\s+", 3);
                
                if (Thread.interrupted()) {
                    remote.println("quit");
                    break;
                }
                
                /* no need to set a separate case
                for download command as it's handled
                server-side.
                 */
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
        } finally {
            userInput.close();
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

}

