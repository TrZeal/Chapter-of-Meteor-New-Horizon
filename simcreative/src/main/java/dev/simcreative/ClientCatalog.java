package dev.simcreative;

/** Client-side copy of the catalog pushed by the server. No client-only classes here. */
public final class ClientCatalog {
    public static volatile ModNetwork.CatalogPayload snapshot;
    public static volatile int generation;
    private ClientCatalog() { }
    public static void set(ModNetwork.CatalogPayload payload) {
        snapshot = payload;
        generation++;
    }
}
