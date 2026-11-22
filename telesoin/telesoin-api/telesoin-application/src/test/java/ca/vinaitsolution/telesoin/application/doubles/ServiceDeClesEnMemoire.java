package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * Service de clés en mémoire, fidèle au contrat du port (suite {@code ContratDuServiceDeCles}) : une clé maîtresse
 * AES par établissement et par version, enveloppe AES-KW, destruction définitive.
 */
public class ServiceDeClesEnMemoire implements ServiceDeCles {

    private final Map<IdentifiantEtablissement, List<SecretKey>> versions = new HashMap<>();
    private final Set<IdentifiantEtablissement> detruits = new HashSet<>();
    private final SecureRandom aleatoire = new SecureRandom();

    @Override
    public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
        List<SecretKey> siennes = versions.computeIfAbsent(etablissement, cle -> new ArrayList<>());
        if (siennes.isEmpty()) {
            siennes.add(nouvelle());
        }
        int version = siennes.size() - 1;
        return new CleEnveloppee(identifiant(etablissement, version),
                appliquer(Cipher.WRAP_MODE, siennes.get(version), cleDeDonnees));
    }

    @Override
    public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
        String prefixe = identifiant(etablissement, 0).replaceAll("/0$", "/");
        if (!cle.versionDeCle().startsWith(prefixe)) {
            throw new RegleMetierViolee("Cette clé enveloppée n'appartient pas à cet établissement.");
        }
        if (detruits.contains(etablissement)) {
            throw new CleDetruite("La clé de l'établissement %s a été détruite.".formatted(etablissement.code()));
        }
        int version = Integer.parseInt(cle.versionDeCle().substring(prefixe.length()));
        return appliquer(Cipher.UNWRAP_MODE, versions.get(etablissement).get(version), cle.octets());
    }

    @Override
    public String pivoter(IdentifiantEtablissement etablissement) {
        List<SecretKey> siennes = versions.computeIfAbsent(etablissement, cle -> new ArrayList<>());
        siennes.add(nouvelle());
        return identifiant(etablissement, siennes.size() - 1);
    }

    @Override
    public void detruire(IdentifiantEtablissement etablissement) {
        versions.remove(etablissement);
        detruits.add(etablissement);
    }

    private static String identifiant(IdentifiantEtablissement etablissement, int version) {
        return "memoire/keys/telesoin-" + etablissement.code().toLowerCase() + "/" + version;
    }

    private SecretKey nouvelle() {
        byte[] octets = new byte[32];
        aleatoire.nextBytes(octets);
        return new SecretKeySpec(octets, "AES");
    }

    private static byte[] appliquer(int mode, SecretKey cle, byte[] octets) {
        try {
            Cipher enveloppe = Cipher.getInstance("AESWrap");
            enveloppe.init(mode, cle);
            return mode == Cipher.WRAP_MODE ? enveloppe.wrap(new SecretKeySpec(octets, "AES"))
                    : enveloppe.unwrap(octets, "AES", Cipher.SECRET_KEY).getEncoded();
        } catch (GeneralSecurityException echec) {
            throw new IllegalStateException(echec);
        }
    }
}
