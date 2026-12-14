package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/** Doubles de la réception depuis I-CLSC (ADR-0112) : le serveur de dépôt, et les faits proposés. */
public final class ReceptionICLSCEnMemoire {

    private ReceptionICLSCEnMemoire() {
    }

    /** Le répertoire où I-CLSC dépose : les fichiers à recevoir, et ceux classés. */
    public static final class Depot implements SourceDeFichiers {

        public final Map<String, byte[]> fichiers = new TreeMap<>();
        public final List<String> classes = new ArrayList<>();

        public void deposer(String nom, String contenu) {
            fichiers.put(nom, contenu.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public List<String> aRecevoir() {
            return List.copyOf(fichiers.keySet());
        }

        @Override
        public byte[] lire(String nom) {
            byte[] contenu = fichiers.get(nom);
            if (contenu == null) {
                // Comme la source SFTP : un lot absent est refusé, jamais rendu vide (contrat, US-651).
                throw new IllegalStateException("Lot absent du dépôt : " + nom);
            }
            return contenu;
        }

        @Override
        public void classer(String nom) {
            fichiers.remove(nom);
            classes.add(nom);
        }
    }

    public static final class Faits implements DepotFaitsICLSC {

        public final Map<UUID, FaitICLSCPropose> faits = new LinkedHashMap<>();

        @Override
        public boolean proposer(FaitICLSCPropose fait) {
            if (faits.values().stream().anyMatch(connu -> connu.etablissement().equals(fait.etablissement())
                    && connu.fait().cle().equals(fait.fait().cle()))) {
                return false;
            }
            faits.put(fait.identifiant(), fait);
            return true;
        }

        @Override
        public void decider(FaitICLSCPropose decide) {
            faits.put(decide.identifiant(), decide);
        }

        @Override
        public Optional<FaitICLSCPropose> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(faits.get(identifiant))
                    .filter(fait -> fait.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<FaitICLSCPropose> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
            return faits.values().stream().filter(fait -> fait.etablissement().equals(contexte.etablissement()))
                    .filter(fait -> !aDeciderSeulement || fait.estADecider()).limit(limite).toList();
        }
    }

    /** Un lot TSI1 entrant, bien formé, de ces lignes de faits. */
    public static String lot(String numero, String etablissement, String... faits) {
        StringBuilder corps = new StringBuilder();
        for (String fait : faits) {
            corps.append(fait).append('\n');
        }
        String empreinte;
        try {
            empreinte = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(corps.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException absente) {
            throw new IllegalStateException(absente);
        }
        return "EN|TSI1|" + etablissement + "|" + numero + "|2027-03-01T10:00:00Z|" + faits.length + "\n" + corps
                + "FIN|" + faits.length + "|" + empreinte + "\n";
    }
}
