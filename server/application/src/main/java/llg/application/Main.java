package llg.application;

import java.io.IOException;
import java.sql.SQLException;
import java.util.concurrent.CountDownLatch;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws IOException, InterruptedException, SQLException {
        BaseStores.open(System.getenv());
        var server = ClientServer.fromEnvironment(System.getenv());
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        new CountDownLatch(1).await();
    }
}
