package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Autorisation écrite de l'organisme d'utiliser l'intelligence artificielle (Contrat 10.26, ADR-0016).
 *
 * <p>Immuable et en ajout seul : les termes accordés ne changent jamais; une restriction ou un retrait
 * s'ajoute comme décision datée (10.26.03). C'est ce qui permet de répondre, après coup, à « l'IA
 * était-elle autorisée ce jour-là, et à quelles conditions ? ».
 */
public final class AutorisationIa {

    private final UUID identifiant;
    private final TermesDeLAutorisationIa termes;
    private final TraceDeSaisie inscription;
    private final List<DecisionDeLOrganisme> decisions;

    public AutorisationIa(UUID identifiant, TermesDeLAutorisationIa termes, TraceDeSaisie inscription,
                          List<DecisionDeLOrganisme> decisions) {
        if (identifiant == null || termes == null || inscription == null) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.autorisation-porte-identifiant-termes-inscription",
                    "Une autorisation porte son identifiant, ses termes et son inscription.");
        }
        this.identifiant = identifiant;
        this.termes = termes;
        this.inscription = inscription;
        this.decisions = (decisions == null ? List.<DecisionDeLOrganisme>of() : decisions).stream()
                .sorted(Comparator.comparing(DecisionDeLOrganisme::effectifDu)
                        .thenComparing(decision -> decision.saisie().a()))
                .toList();
    }

    public UUID identifiant() {
        return identifiant;
    }

    public TermesDeLAutorisationIa termes() {
        return termes;
    }

    public TraceDeSaisie inscription() {
        return inscription;
    }

    public List<DecisionDeLOrganisme> decisions() {
        return decisions;
    }

    public Optional<DecisionDeLOrganisme> retrait() {
        return decisions.stream().filter(decision -> decision.nature() == NatureDeLaDecisionIa.RETRAIT).findFirst();
    }

    public EtatDeLAutorisationIa etatLe(LocalDate jour) {
        if (retrait().filter(retrait -> retrait.estEffectiveLe(jour)).isPresent()) {
            return EtatDeLAutorisationIa.RETIREE;
        }
        if (jour.isBefore(termes.periode().du())) {
            return EtatDeLAutorisationIa.A_VENIR;
        }
        return termes.periode().couvre(jour) ? EtatDeLAutorisationIa.EN_VIGUEUR : EtatDeLAutorisationIa.EXPIREE;
    }

    public boolean estEnVigueurLe(LocalDate jour) {
        return etatLe(jour) == EtatDeLAutorisationIa.EN_VIGUEUR;
    }

    /** Conditions applicables ce jour-là : celles de l'autorisation, puis chaque restriction entrée en effet. */
    public List<String> conditionsLe(LocalDate jour) {
        List<String> conditions = new ArrayList<>();
        termes.conditionsInitiales().ifPresent(conditions::add);
        decisions.stream()
                .filter(decision -> decision.nature() == NatureDeLaDecisionIa.RESTRICTION)
                .filter(decision -> decision.estEffectiveLe(jour))
                .forEach(decision -> conditions.add(decision.texte()));
        return List.copyOf(conditions);
    }

    /**
     * Consigne une restriction ou un retrait.
     *
     * <p>Jamais rétroactif : l'usage passé a eu lieu sous l'autorisation telle qu'elle était, et le
     * registre doit continuer de le dire. Rien ne s'ajoute après un retrait — une nouvelle autorisation
     * s'inscrit à part, avec son propre écrit.
     */
    public AutorisationIa decider(DecisionDeLOrganisme decision, LocalDate aujourdHui) {
        if (decision.effectifDu().isBefore(aujourdHui)) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.decision-organisme-inscrit-retroactivement-choisissez-aujourd-hui",
                    "Une décision de l'organisme ne s'inscrit pas rétroactivement : choisissez aujourd'hui ou "
                    + "une date future.");
        }
        if (retrait().isPresent()) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.autorisation-retiree-inscrivez-nouvelle-autorisation-organisme-accorde",
                    "Cette autorisation est déjà retirée : inscrivez une nouvelle autorisation si l'organisme "
                    + "en accorde une.");
        }
        if (termes.periode().fin().filter(fin -> decision.effectifDu().isAfter(fin)).isPresent()) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.autorisation-aura-expire-date-decision-sans-objet",
                    "Cette autorisation aura expiré à cette date : la décision est sans objet.");
        }
        List<DecisionDeLOrganisme> suivantes = new ArrayList<>(decisions);
        suivantes.add(decision);
        return new AutorisationIa(identifiant, termes, inscription, suivantes);
    }
}
