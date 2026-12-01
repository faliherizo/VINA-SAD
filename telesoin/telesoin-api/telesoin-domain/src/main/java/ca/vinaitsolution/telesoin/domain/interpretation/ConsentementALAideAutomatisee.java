package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Décision de l'usager quant à l'emploi d'une aide automatisée sur son dossier.
 *
 * <p>Objet du système, non case à cocher — même position qu'au document 6 de la réponse à l'avis
 * pour les consentements d'accès : daté, imputable, révisable, et <strong>opposable par défaut</strong>.
 * Sans décision consignée, aucune lecture automatisée n'est produite. Le silence n'est pas un
 * consentement, et un consentement présumé est le défaut qu'aucune vérification a posteriori ne
 * rattrape : la donnée est partie.
 *
 * <p>Distinct du {@code Consentement} d'accès, qui autorise une <em>personne</em> — un proche
 * aidant, un milieu de vie — à voir le dossier. Ici, personne n'est autorisé : c'est un traitement
 * qui l'est. Les confondre dans un seul objet ferait qu'une révocation d'accès emporterait le refus
 * de l'aide, ou l'inverse.
 *
 * <p>La décision est <em>refusable après avoir été accordée</em> : c'est une nouvelle décision, non
 * une modification de la première. Le dossier conserve donc l'ordre dans lequel la personne a changé
 * d'avis.
 */
public record ConsentementALAideAutomatisee(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        boolean accorde,
        boolean autoriseLeRedacteurDistant,
        Instant decideA,
        String recueilliPar,
        String note) {

    public ConsentementALAideAutomatisee {
        Objects.requireNonNull(usager, "L'usager est obligatoire.");
        Objects.requireNonNull(etablissement, "L'établissement est obligatoire.");
        if (decideA == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.date-decision-obligatoire",
                    "La date de la décision est obligatoire.");
        }
        if (recueilliPar == null || recueilliPar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.toute-decision-consentement-imputable-qui-recueillie",
                    "Toute décision de consentement est imputable à qui l'a recueillie.");
        }
        if (!accorde && autoriseLeRedacteurDistant) {
            throw new RegleMetierViolee("refus.domaine.interpretation.refuser-aide-automatisee-autoriser-redacteur-distant-contredisent",
                    "Refuser l'aide automatisée et autoriser un rédacteur distant se contredisent.");
        }
        note = note == null || note.isBlank() ? null : note.strip();
        recueilliPar = recueilliPar.strip();
    }

    /** Décision par défaut lorsqu'aucune n'a été consignée : refus. */
    public static ConsentementALAideAutomatisee aucuneDecision(IdentifiantUsager usager,
                                                               IdentifiantEtablissement etablissement) {
        return new ConsentementALAideAutomatisee(usager, etablissement, false, false, Instant.EPOCH,
                "aucune décision consignée", null);
    }

    /**
     * L'aide automatisée peut-elle s'exercer, sachant que le rédacteur retenu transmet ou non des
     * données hors du parc ?
     *
     * <p>Deux consentements distincts, parce que ce ne sont pas les mêmes risques : accepter qu'une
     * machine relise son dossier n'est pas accepter que ses données quittent l'établissement. Une
     * personne peut consentir au premier et refuser le second, et le système doit alors lui offrir
     * la lecture locale plutôt que rien.
     */
    public boolean autorise(boolean leRedacteurTransmetHorsDuParc) {
        if (!accorde) {
            return false;
        }
        return !leRedacteurTransmetHorsDuParc || autoriseLeRedacteurDistant;
    }

    public Optional<String> noteEventuelle() {
        return Optional.ofNullable(note);
    }
}
