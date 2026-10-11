package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class InputHandler implements Runnable {

    Socket socket;

    public InputHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        Scanner userInput = new Scanner(System.in);

        try {
            PrintWriter remote = new PrintWriter(this.socket.getOutputStream(), true);
            
            boolean loop = true;
            while (loop) {
                String request = userInput.nextLine();
                String[] requestBody = request.split(" ");
                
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
        if (requestBody.length < 2 || requestBody[1] == null) {
            remote.println(requestBody[0]);
            return;
        }
        String requestType = requestBody[1];
        if (requestType.equals("local")) {
            //to be implemented
        } else if (requestType.equals("remote")) {
            remote.println("listdata remote");
        }
    }

    private void handleAdd(PrintWriter remote, String[] requestBody) {
        if (requestBody.length < 3) {
            remote.println(requestBody[0]);
            return;
        }
        String resourceName = requestBody[1];
        String resourceContent = requestBody[2];
        //to be further implemented
    }

}

