import java.util.concurrent.CyclicBarrier;
import java.io.*;
import java.util.*;

public class Tema1 {
    public static int numThreads;
    public static int nrJsonFiles, nrInputFiles;

    public static void main(String[] args) {
        numThreads = Integer.parseInt(args[0]);
        String articlesFilePath = args[1];
        String inputFilePath = args[2];

        File articlesFile = new File(articlesFilePath);
        File inputFile = new File(inputFilePath);

        MyThread[] threads = new MyThread[numThreads];
        CyclicBarrier barrier = new CyclicBarrier(numThreads);

        try {
            Scanner scannerArticles = new Scanner(articlesFile);
            nrJsonFiles = scannerArticles.nextInt();
            scannerArticles.nextLine();

            String jsonFiles[] = new String[nrJsonFiles];
            
            // get the articles.txt's directory
            File articlesDir = articlesFile.getAbsoluteFile().getParentFile();
            
            for (int i = 0; i < nrJsonFiles; i++) {
                String path = scannerArticles.nextLine();

                // get real path
                File jsonFile = new File(articlesDir, path);
                jsonFiles[i] = jsonFile.getAbsolutePath();
            }
            scannerArticles.close();

            Scanner scannerInput = new Scanner(inputFile);
            nrInputFiles = scannerInput.nextInt();
            scannerInput.nextLine();

            String inputFiles[] = new String[nrInputFiles];
            
            // get the inputs.txt's directory
            File inputsDir = inputFile.getAbsoluteFile().getParentFile();

            for (int i = 0; i < nrInputFiles; i++) {
                String path = scannerInput.nextLine();
                
                // get real path
                File inFile = new File(inputsDir, path);
                inputFiles[i] = inFile.getAbsolutePath();
            }
            scannerInput.close();

            for (int i = 0; i < numThreads; i++) {
                threads[i] = new MyThread(i, jsonFiles, inputFiles, barrier);
                threads[i].start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        for (int i = 0; i < numThreads; i++) {
            try {
                threads[i].join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }
}