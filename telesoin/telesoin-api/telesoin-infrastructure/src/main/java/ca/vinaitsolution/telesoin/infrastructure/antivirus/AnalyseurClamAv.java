package ca.vinaitsolution.telesoin.infrastructure.antivirus;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalEnClair;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalVersLeService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

/**
 * Adaptateur ClamAV du port {@link AnalyseurDeFichiers} (ADR-0094) : le contenu est transmis au service {@code clamd}
 * par la commande {@code INSTREAM}, en TCP, sans bibliothèque tierce — morceaux préfixés de leur longueur sur quatre
 * octets (ordre réseau), clos par un morceau vide; {@code clamd} répond {@code stream: OK},
 * {@code stream: <signature> FOUND} ou une erreur.
 *
 * <p>Conforme au contrat du port : un service injoignable, un délai dépassé, un fichier au-delà de la limite (celle
 * de l'adaptateur, vérifiée avant tout envoi, ou le {@code StreamMaxLength} du service) ou une réponse inattendue
 * donnent « non analysé » avec la raison, jamais une exception ni un « sain ». Le contenu ne quitte que vers le
 * service désigné par la configuration; il n'est jamais écrit sur disque ici.
 *
 * <p>Le canal est une donnée de configuration (ADR-0131) : en clair sur le poste de développement, en TLS vérifié
 * ailleurs — {@code clamd} n'offrant pas TLS, un relais TLS partage son espace réseau et {@code clamd} n'écoute que
 * sur la boucle locale. Un certificat refusé donne « non analysé », comme un service injoignable.
 */
public class AnalyseurClamAv implements AnalyseurDeFichiers {

    static final int MORCEAU = 64 * 1024;
    static final int REPONSE_MAXIMALE = 1024;
    private static final byte[] COMMANDE = "zINSTREAM\0".getBytes(StandardCharsets.US_ASCII);
    private static final String TROUVE = " FOUND";

    private final Service service;
    private final CanalVersLeService canal;

    /** Où joindre {@code clamd}, combien attendre, et la plus grande taille qu'on lui confie. */
    public record Service(String hote, int port, Duration delaiDeConnexion, Duration delaiDeReponse,
                          long tailleMaximale) {

        public Service {
            if (hote == null || hote.isBlank()) {
                throw new IllegalArgumentException("L'hôte du service ClamAV est obligatoire.");
            }
            if (port < 1 || port > 65_535) {
                throw new IllegalArgumentException("Le port du service ClamAV est entre 1 et 65535.");
            }
            Objects.requireNonNull(delaiDeConnexion, "delaiDeConnexion");
            Objects.requireNonNull(delaiDeReponse, "delaiDeReponse");
            if (tailleMaximale <= 0) {
                throw new IllegalArgumentException("La taille maximale analysée est positive.");
            }
        }
    }

    /** Joint {@code clamd} en clair : poste de développement seulement. */
    public AnalyseurClamAv(Service service) {
        this(service, new CanalEnClair());
    }

    public AnalyseurClamAv(Service service, CanalVersLeService canal) {
        this.service = Objects.requireNonNull(service, "service");
        this.canal = Objects.requireNonNull(canal, "canal");
    }

    @Override
    public Analyse analyser(String nomDuFichier, byte[] contenu) {
        byte[] octets = contenu == null ? new byte[0] : contenu;
        if (octets.length > service.tailleMaximale()) {
            return Analyse.nonAnalysee("Fichier de %d octets au-delà de la limite d'analyse antivirus (%d octets)."
                    .formatted(octets.length, service.tailleMaximale()));
        }
        try (Socket connexion = canal.ouvrir(service.hote(), service.port(), service.delaiDeConnexion())) {
            connexion.setSoTimeout((int) service.delaiDeReponse().toMillis());
            transmettre(connexion.getOutputStream(), octets);
            return interpreter(lireLaReponse(connexion.getInputStream()));
        } catch (SocketTimeoutException delai) {
            return Analyse.nonAnalysee("Délai dépassé : le service antivirus n'a pas répondu à temps.");
        } catch (IOException indisponible) {
            return Analyse.nonAnalysee("Service antivirus indisponible : " + Objects.requireNonNullElse(
                    indisponible.getMessage(), indisponible.getClass().getSimpleName()));
        }
    }

    private static void transmettre(OutputStream sortie, byte[] octets) throws IOException {
        sortie.write(COMMANDE);
        for (int debut = 0; debut < octets.length; debut += MORCEAU) {
            int longueur = Math.min(MORCEAU, octets.length - debut);
            sortie.write(ByteBuffer.allocate(Integer.BYTES).putInt(longueur).array());
            sortie.write(octets, debut, longueur);
        }
        sortie.write(new byte[Integer.BYTES]);
        sortie.flush();
    }

    /** La réponse jusqu'au zéro terminal; une réponse tronquée ou démesurée est une erreur d'entrée-sortie. */
    static String lireLaReponse(InputStream entree) throws IOException {
        ByteArrayOutputStream reponse = new ByteArrayOutputStream();
        int octet = entree.read();
        while (octet > 0 && reponse.size() < REPONSE_MAXIMALE) {
            reponse.write(octet);
            octet = entree.read();
        }
        if (octet != 0) {
            throw new IOException("Réponse de clamd incomplète.");
        }
        return reponse.toString(StandardCharsets.UTF_8).strip();
    }

    /** {@code stream: OK}, {@code stream: <signature> FOUND}, ou toute autre réponse : une erreur du service. */
    static Analyse interpreter(String reponse) {
        String corps = reponse.startsWith("stream:") ? reponse.substring("stream:".length()).strip() : reponse;
        if (corps.equals("OK")) {
            return new Analyse(EtatDAnalyse.SAIN, "ClamAV : aucune menace détectée.");
        }
        if (corps.endsWith(TROUVE)) {
            return new Analyse(EtatDAnalyse.MENACE, corps.substring(0, corps.length() - TROUVE.length()).strip());
        }
        if (corps.contains("size limit exceeded")) {
            return Analyse.nonAnalysee("Fichier au-delà de la limite d'analyse du service ClamAV (StreamMaxLength).");
        }
        return Analyse.nonAnalysee("Le service ClamAV n'a pas pu analyser le fichier : " + corps);
    }
}
