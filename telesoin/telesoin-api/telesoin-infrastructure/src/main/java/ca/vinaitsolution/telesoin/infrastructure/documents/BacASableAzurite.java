package ca.vinaitsolution.telesoin.infrastructure.documents;

/**
 * Accès au bac à sable Azurite (ADR-0061) : son compte de développement et la clé que Microsoft publie pour lui. Ce
 * n'est pas un secret — elle est la même pour tous les émulateurs — et elle ne sert jamais contre un compte réel, qui
 * s'atteint par l'identité gérée de la plateforme.
 */
public final class BacASableAzurite {

    public static final String COMPTE = "devstoreaccount1";
    private static final String CLE_PUBLIEE = "Eby8vdM02xNOcqFlqUwJPLlmEtlCDXJ1OUzFT50uSRZ6IFsu"
            + "Fq2UVErCz4I6tq/K1SZFPTOtr/KBHBeksoGMGw==";

    private BacASableAzurite() {
    }

    /** La chaîne de connexion de l'émulateur, pour l'adresse Blob donnée (http://hôte:port/devstoreaccount1). */
    public static String chaineDeConnexion(String adresseBlob) {
        return "DefaultEndpointsProtocol=http;AccountName=" + COMPTE + ";AccountKey=" + CLE_PUBLIEE
                + ";BlobEndpoint=" + adresseBlob + ";";
    }
}
