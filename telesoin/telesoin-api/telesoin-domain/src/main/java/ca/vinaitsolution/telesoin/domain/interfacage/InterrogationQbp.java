package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * L'interrogation de l'index patient maître, QBP^Q22, et la lecture de sa réponse, RSP^K22 (critère 19.9, ADR-0111).
 *
 * @param identifiant identifiant de contrôle (MSH-10), que la réponse reprend en MSA-2 et QAK-1
 * @param etablissement établissement qui interroge (MSH-4)
 */
public record InterrogationQbp(String identifiant, String etablissement, Criteres criteres) {

    /** Nombre de réponses demandées (RCP-2) : au-delà, la recherche est à préciser. */
    public static final int LIMITE = 20;
    private static final Delimiteurs D = Delimiteurs.NORMAUX;

    /** Ce qu'on cherche : un NAM, un identifiant de l'index, ou un nom et un prénom, la naissance au besoin. */
    public record Criteres(Optional<String> nam, Optional<ReglesDesSituations.IdentifiantDuPatient> identifiant,
                           String nom, String prenom, Optional<LocalDate> naissance) {

        public Criteres {
            nom = nom == null ? "" : nom.strip();
            prenom = prenom == null ? "" : prenom.strip();
            if (nam.isEmpty() && identifiant.isEmpty() && (nom.isEmpty() || prenom.isEmpty())) {
                throw new RegleMetierViolee("refus.domaine.interfacage.cherchez-numero-assurance-maladie-nom-prenom",
                        "Cherchez par numéro d'assurance maladie, ou par nom et prénom.");
            }
        }

        private List<String> parametres() {
            List<String> parametres = new ArrayList<>();
            nam.ifPresent(valeur -> parametres.addAll(List.of("@PID.3.1^" + D.echapper(valeur), "@PID.3.4^RAMQ",
                    "@PID.3.5^JHN")));
            identifiant.ifPresent(valeur -> parametres.addAll(List.of("@PID.3.1^" + D.echapper(valeur.valeur()),
                    "@PID.3.4^" + D.echapper(valeur.autorite()))));
            ajouter(parametres, "@PID.5.1.1", nom);
            ajouter(parametres, "@PID.5.2", prenom);
            naissance.ifPresent(date -> parametres.add("@PID.7.1^" + DateTimeFormatter.BASIC_ISO_DATE.format(date)));
            return parametres;
        }

        private static void ajouter(List<String> parametres, String champ, String valeur) {
            if (!valeur.isEmpty()) {
                parametres.add(champ + "^" + D.echapper(valeur));
            }
        }
    }

    /** Les personnes que l'index propose; {@code illisibles} compte celles dont l'identité reçue est invalide. */
    public record Reponse(List<IdentiteRecue> personnes, int illisibles) {

        public Reponse {
            personnes = List.copyOf(personnes);
        }
    }

    /** Le message QBP^Q22, ses segments séparés par un retour de chariot. */
    public String composer(Instant instant, ZoneId fuseau) {
        String msh = String.join("|", "MSH", D.encodage(), "TELESOIN", D.echapper(etablissement), "IPM", "",
                HorodatageHl7.ecrire(instant, fuseau), "", "QBP^Q22^QBP_Q21", identifiant, "P", "2.5");
        String qpd = String.join("|", "QPD", "Q22^Find Candidates^HL7nnn", identifiant,
                String.join("~", criteres.parametres()));
        return String.join("\r", msh, qpd, "RCP|I|" + LIMITE + "^RD") + "\r";
    }

    /**
     * La réponse lue : MSA doit accepter, reprendre l'identifiant, et QAK dire OK ou NF (aucune personne). Tout le
     * reste est un refus, avec l'explication de l'index.
     */
    public Reponse lire(String recue) {
        AccuseHl7.Reponse accuse = AccuseHl7.lire(recue);
        if (accuse.code() != CodeDAccuse.AA) {
            throw new IndexPatientIndisponible("L'index patient refuse l'interrogation : " + accuse.explication());
        }
        MessageHl7 message = MessageHl7.analyser(recue);
        String type = message.segments().getFirst().champ(9);
        String statut = message.premier("QAK").map(qak -> qak.champ(2)).orElse("");
        if (!"RSP".equals(type) || !identifiant.equals(message.exiger("MSA").champ(2))
                || !List.of("OK", "NF").contains(statut)) {
            throw new IndexPatientIndisponible("L'index patient a rendu une réponse inattendue (statut « " + statut
                    + " »).");
        }
        return "NF".equals(statut) ? new Reponse(List.of(), 0) : personnes(message.tous("PID"));
    }

    private static Reponse personnes(List<SegmentHl7> pids) {
        List<IdentiteRecue> lues = new ArrayList<>();
        for (SegmentHl7 pid : pids) {
            try {
                lues.add(IdentiteRecue.lire(pid));
            } catch (RefusHl7 illisible) {
                // Comptée à « illisibles » : une identité invalide ne se propose pas, et n'empêche pas les autres.
                continue;
            }
        }
        return new Reponse(lues, pids.size() - lues.size());
    }
}
