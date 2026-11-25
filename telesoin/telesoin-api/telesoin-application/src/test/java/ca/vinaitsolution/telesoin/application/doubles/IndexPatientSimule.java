package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SegmentHl7;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Un index patient simulé (ADR-0111) : il lit le QBP^Q22 et rend un RSP^K22. Il filtre sur l'identifiant demandé; un
 * nom ou un NAM rendent toutes ses personnes. Son comportement se règle : vide, refus, muet ou bavard.
 */
public final class IndexPatientSimule implements EmetteurHl7 {

    /** Les segments PID connus, par identifiant de l'index. */
    public final Map<String, String> personnes = new LinkedHashMap<>();
    /** Ce qu'il a reçu. */
    public final List<MessageHl7> recus = new ArrayList<>();
    public String refus;
    public boolean muet;
    /** Une réponse imposée, telle quelle. */
    public String imposee;

    @Override
    public String envoyer(String brut) {
        if (muet) {
            throw new IllegalStateException("délai dépassé");
        }
        MessageHl7 message = MessageHl7.analyser(brut);
        recus.add(message);
        return imposee != null ? imposee : repondre(message);
    }

    private String repondre(MessageHl7 message) {
        String identifiant = message.entete().identifiant();
        String entete = "MSH|^~\\&|IPM|RSS|TELESOIN||20270301100000||RSP^K22^RSP_K21|R1|P|2.5\r";
        if (refus != null) {
            return entete + "MSA|AE|" + identifiant + "|" + refus + "\r";
        }
        SegmentHl7 qpd = message.exiger("QPD");
        List<String> demandes = qpd.repetitions(3).stream().filter(parametre -> parametre.startsWith("@PID.3.1^"))
                .map(parametre -> parametre.substring(9)).filter(personnes::containsKey).toList();
        List<String> pids = demandes.isEmpty() ? List.copyOf(personnes.values())
                : demandes.stream().map(personnes::get).toList();
        return entete + "MSA|AA|" + identifiant + "\rQAK|" + identifiant + "|" + (pids.isEmpty() ? "NF" : "OK") + "\r"
                + String.join("", pids);
    }
}
