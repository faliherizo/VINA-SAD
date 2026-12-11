package ca.vinaitsolution.telesoin.domain.partenaire;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Les avis du portail d'un partenaire (critère 8.6, ADR-0047), relus des faits à chaque lecture plutôt que
 * tenus dans une table parallèle (AD-26) : une demande en attente de réponse l'est tant qu'elle n'a pas de
 * réponse, quel que soit son âge; une modification ou un message se montre pendant la fenêtre de rappel; une
 * échéance, dès qu'elle tombe dans l'horizon d'anticipation, et tant qu'elle n'est pas réglée.
 */
public final class FilDesAvis {

    /** Fenêtre pendant laquelle un fait passé reste un avis. */
    public static final Duration FENETRE = Duration.ofDays(30);

    /** Horizon d'anticipation d'une échéance de demande. */
    public static final Duration HORIZON_DES_ECHEANCES = Duration.ofDays(7);

    /** Un avis : sa nature, l'instant du fait ou de l'échéance, et ce qu'il désigne (orientation, mandat…). */
    public record Avis(NatureDAvis nature, Instant le, UUID reference) {

        public Avis {
            Objects.requireNonNull(nature, "nature");
            Objects.requireNonNull(le, "le");
            Objects.requireNonNull(reference, "reference");
        }
    }

    private final Instant maintenant;
    private final List<Avis> avis = new ArrayList<>();

    public FilDesAvis(Instant maintenant) {
        this.maintenant = Objects.requireNonNull(maintenant, "maintenant");
    }

    /** Une orientation qui attend la réponse du partenaire : un avis tant qu'elle attend. */
    public FilDesAvis demandeEnAttente(UUID orientation, Instant proposeeLe) {
        avis.add(new Avis(NatureDAvis.NOUVELLE_DEMANDE, proposeeLe, orientation));
        return this;
    }

    /** Un fait passé — retrait, fin de mandat, message, prise en charge —, s'il est dans la fenêtre. */
    public FilDesAvis fait(NatureDAvis nature, UUID reference, Instant le) {
        if (!le.isBefore(maintenant.minus(FENETRE)) && !le.isAfter(maintenant)) {
            avis.add(new Avis(nature, le, reference));
        }
        return this;
    }

    /**
     * Une modification de l'établissement (US-617, ADR-0218), si elle tombe dans la fenêtre. Elle doit concerner le
     * partenaire de ce fil : une modification d'un autre partenaire est un défaut de sa source, et le fil la refuse
     * plutôt que de l'aviser (critère 8.3).
     *
     * @throws AvisEtrangerAuPartenaire si la modification concerne un autre partenaire
     */
    public FilDesAvis modification(UUID partenaireDuFil, ModificationAAviser modification) {
        if (!modification.concerne(partenaireDuFil)) {
            throw new AvisEtrangerAuPartenaire(modification.nature());
        }
        return fait(modification.nature(), modification.reference(), modification.le());
    }

    /** L'échéance d'une demande confiée sous un mandat en cours, dès qu'elle tombe dans l'horizon. */
    public FilDesAvis echeanceDeLaDemande(UUID mandat, Instant echeance) {
        if (!echeance.isAfter(maintenant.plus(HORIZON_DES_ECHEANCES))) {
            avis.add(new Avis(NatureDAvis.ECHEANCE_DE_LA_DEMANDE, echeance, mandat));
        }
        return this;
    }

    /** La fin d'une entente, si elle vient dans la fenêtre et n'est pas déjà passée. */
    public FilDesAvis finDEntente(UUID entente, Instant fin) {
        if (!fin.isBefore(maintenant) && !fin.isAfter(maintenant.plus(FENETRE))) {
            avis.add(new Avis(NatureDAvis.FIN_D_ENTENTE, fin, entente));
        }
        return this;
    }

    /** Les avis, ceux qui attendent un geste d'abord, puis les plus récents. */
    public List<Avis> avis() {
        return avis.stream().sorted(Comparator.comparing((Avis un) -> !un.nature().actionRequise())
                .thenComparing(Avis::le, Comparator.reverseOrder())).toList();
    }
}
