package ca.vinaitsolution.telesoin.application.cles;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Chiffrement au repos en enveloppe (Devis 16.8, ADR-0060) : chaque contenu reçoit sa propre clé de données
 * AES-256, tirée au hasard, qui le chiffre en AES-GCM — chiffrement authentifié : une altération se détecte au
 * déchiffrement. La clé de données est enveloppée par la clé maîtresse de l'établissement, au service de clés,
 * et voyage avec le chiffré; elle n'est jamais écrite en clair.
 *
 * <p>Format du chiffré : {@code TSC1} · longueur et version de la clé maîtresse · longueur et clé enveloppée ·
 * vecteur d'initialisation (12 octets) · chiffré et étiquette d'authentification (16 octets). L'établissement est
 * lié au chiffré comme donnée authentifiée : un chiffré copié vers un autre établissement ne se déchiffre pas.
 */
public class ChiffrerAuRepos implements ChiffrementDesDonnees {

    static final byte[] ENTETE = "TSC1".getBytes(StandardCharsets.US_ASCII);
    private static final int OCTETS_DE_CLE = 32;
    private static final int OCTETS_DE_VECTEUR = 12;
    private static final int BITS_D_ETIQUETTE = 128;
    private static final String ALGORITHME = "AES/GCM/NoPadding";

    private final ServiceDeCles service;
    private final GererLesCles cles;
    private final SecureRandom aleatoire;

    public ChiffrerAuRepos(ServiceDeCles service, GererLesCles cles, SecureRandom aleatoire) {
        this.service = service;
        this.cles = cles;
        this.aleatoire = aleatoire;
    }

    @Override
    public byte[] chiffrer(IdentifiantEtablissement etablissement, byte[] clair) {
        if (cles.estDetruite(etablissement)) {
            // Sans ce refus, le service de clés recréerait en silence une clé du même nom : un établissement
            // détruit redeviendrait chiffrable, et l'attestation de destruction mentirait.
            throw new CleDetruite("La clé de cet établissement a été détruite : plus rien ne s'y chiffre.");
        }
        byte[] cleDeDonnees = new byte[OCTETS_DE_CLE];
        byte[] vecteur = new byte[OCTETS_DE_VECTEUR];
        aleatoire.nextBytes(cleDeDonnees);
        aleatoire.nextBytes(vecteur);
        try {
            boolean premiere = !cles.estGeneree(etablissement);
            CleEnveloppee enveloppee = service.envelopper(etablissement, cleDeDonnees);
            if (premiere) {
                cles.generee(etablissement, enveloppee.versionDeCle());
            }
            byte[] chiffre = transformer(Cipher.ENCRYPT_MODE, cleDeDonnees, vecteur, etablissement, clair);
            return assembler(enveloppee, vecteur, chiffre);
        } finally {
            Arrays.fill(cleDeDonnees, (byte) 0);
        }
    }

    @Override
    public byte[] dechiffrer(IdentifiantEtablissement etablissement, byte[] chiffre) {
        ByteBuffer lecture = ByteBuffer.wrap(chiffre);
        byte[] entete = lire(lecture, ENTETE.length);
        if (!Arrays.equals(entete, ENTETE)) {
            throw new RegleMetierViolee("refus.application.cles.contenu-chiffre-plateforme",
                    "Ce contenu n'est pas un chiffré de la plateforme.");
        }
        String version = new String(lire(lecture, lecture.getInt()), StandardCharsets.UTF_8);
        CleEnveloppee enveloppee = new CleEnveloppee(version, lire(lecture, lecture.getInt()));
        byte[] vecteur = lire(lecture, OCTETS_DE_VECTEUR);
        byte[] corps = lire(lecture, lecture.remaining());
        byte[] cleDeDonnees = service.desenvelopper(etablissement, enveloppee);
        try {
            return transformer(Cipher.DECRYPT_MODE, cleDeDonnees, vecteur, etablissement, corps);
        } finally {
            Arrays.fill(cleDeDonnees, (byte) 0);
        }
    }

    private static byte[] transformer(int mode, byte[] cle, byte[] vecteur, IdentifiantEtablissement etablissement,
                                      byte[] entree) {
        try {
            Cipher chiffre = Cipher.getInstance(ALGORITHME);
            chiffre.init(mode, new SecretKeySpec(cle, "AES"), new GCMParameterSpec(BITS_D_ETIQUETTE, vecteur));
            chiffre.updateAAD(etablissement.code().getBytes(StandardCharsets.UTF_8));
            return chiffre.doFinal(entree);
        } catch (GeneralSecurityException echec) {
            // Étiquette refusée : contenu altéré, ou chiffré d'un autre établissement.
            throw new RegleMetierViolee("refus.application.cles.contenu-chiffre-altere-appartient-etablissement",
                    "Ce contenu chiffré est altéré ou n'appartient pas à cet établissement.");
        }
    }

    private static byte[] assembler(CleEnveloppee enveloppee, byte[] vecteur, byte[] chiffre) {
        byte[] version = enveloppee.versionDeCle().getBytes(StandardCharsets.UTF_8);
        byte[] cle = enveloppee.octets();
        return ByteBuffer.allocate(ENTETE.length + 4 + version.length + 4 + cle.length + vecteur.length
                        + chiffre.length)
                .put(ENTETE).putInt(version.length).put(version).putInt(cle.length).put(cle).put(vecteur).put(chiffre)
                .array();
    }

    private static byte[] lire(ByteBuffer lecture, int longueur) {
        if (longueur < 0 || longueur > lecture.remaining()) {
            throw new RegleMetierViolee("refus.application.cles.contenu-chiffre-tronque-mal-forme",
                    "Ce contenu chiffré est tronqué ou mal formé.");
        }
        byte[] octets = new byte[longueur];
        lecture.get(octets);
        return octets;
    }
}
