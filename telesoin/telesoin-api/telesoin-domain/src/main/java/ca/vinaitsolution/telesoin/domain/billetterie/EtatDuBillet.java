package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * L'état d'une demande de soutien, déduit de son historique (ADR-0105) : jamais saisi, toujours relu des faits. Le
 * cycle (processus de soutien, 12 § 1) dit ce que chaque fait exige de l'état où il survient, et l'état qu'il laisse.
 */
public enum EtatDuBillet {
    /** Reçue, numérotée, en attente d'un technicien. */
    OUVERT,
    /** Un technicien s'en occupe (« retour d'appel », Contrat 10.19.04), ou elle a été rouverte. */
    PRIS_EN_CHARGE,
    /** Une correction ou un contournement est appliqué (Contrat 10.19.05). */
    RESOLU,
    /** Close, avec l'accord du demandeur ou par le soutien après résolution. */
    FERME;

    /** L'état que laisse le fait, survenu dans cet état; refusé s'il ne peut y survenir. */
    EtatDuBillet apres(NatureDeLEvenement nature) {
        return switch (nature) {
            case OUVERTURE -> throw new RegleMetierViolee("refus.domaine.billetterie.demande-ouvre-fois",
                    "Une demande ne s'ouvre qu'une fois.");
            case QUALIFICATION -> exiger(EnumSet.of(OUVERT, PRIS_EN_CHARGE), this, () -> new RegleMetierViolee(
                    "refus.domaine.billetterie.seule-demande-non-resolue-se-qualifie", "Seule une demande non résolue se qualifie."));
            case PRISE_EN_CHARGE -> exiger(EnumSet.of(OUVERT), PRIS_EN_CHARGE, () -> new RegleMetierViolee(
                    "refus.domaine.billetterie.seule-demande-ouverte-se-prend-en-charge", "Seule une demande ouverte se prend en charge."));
            case COMMENTAIRE, RATTACHEMENT_D_INCIDENT -> exiger(EnumSet.complementOf(EnumSet.of(FERME)), this,
                    () -> new RegleMetierViolee("refus.domaine.billetterie.demande-fermee-ne-recoit-plus-rien",
                            "Une demande fermée ne reçoit plus rien : ouvrez-en une autre."));
            case RESOLUTION -> exiger(EnumSet.of(PRIS_EN_CHARGE), RESOLU, () -> new RegleMetierViolee(
                    "refus.domaine.billetterie.seule-demande-prise-en-charge-se-resout", "Seule une demande prise en charge se résout."));
            case FERMETURE -> exiger(EnumSet.of(RESOLU), FERME, () -> new RegleMetierViolee(
                    "refus.domaine.billetterie.seule-demande-resolue-se-ferme", "Seule une demande résolue se ferme."));
            case REOUVERTURE -> exiger(EnumSet.of(RESOLU, FERME), PRIS_EN_CHARGE,
                    () -> new RegleMetierViolee("refus.domaine.billetterie.seule-demande-resolue-se-rouvre",
                            "Seule une demande résolue se rouvre."));
            case RETABLISSEMENT_D_INCIDENT -> this;
        };
    }

    private EtatDuBillet exiger(Set<EtatDuBillet> admis, EtatDuBillet suivant, Supplier<RegleMetierViolee> refus) {
        if (!admis.contains(this)) {
            throw refus.get();
        }
        return suivant;
    }
}
