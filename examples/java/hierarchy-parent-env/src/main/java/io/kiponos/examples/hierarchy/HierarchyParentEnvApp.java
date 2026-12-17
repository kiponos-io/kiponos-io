package io.kiponos.examples.hierarchy;

import io.kiponos.sdk.Kiponos;
import io.kiponos.sdk.configs.Folder;

/**
 * Prints checkout db host, db port, and log level for the connected profile.
 * Parent links are resolved by the hub. This process only calls get.
 */
public final class HierarchyParentEnvApp {
    public static void main(String[] args) throws Exception {
        Kiponos kiponos = Kiponos.createForCurrentTeam();
        try {
            Folder root = kiponos.getRootFolder();
            Folder db = root.folderOrCreate("checkout").folderOrCreate("db");
            Folder log = root.folderOrCreate("checkout").folderOrCreate("log");
            FeatureCheckout view = FeatureCheckout.of(
                    read(db, "host"),
                    read(db, "port"),
                    read(log, "level"));
            System.out.println("host=" + view.host());
            System.out.println("port=" + view.port());
            System.out.println("level=" + view.logLevel());
            Thread.sleep(1200L);
        } finally {
            kiponos.disconnect();
        }
    }

    static String read(Folder folder, String key) {
        if (folder == null || !folder.hasKey(key)) {
            return "";
        }
        String value = folder.get(key);
        return value == null ? "" : value;
    }

    private HierarchyParentEnvApp() {}
}
