package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * D'où vient un questionnaire, et à quelles conditions il peut servir.
 *
 * <p>La section 10.3 de l'avis demande d'« utiliser des questionnaires validés lorsque les droits le
 * permettent ». Deux obstacles distincts s'y cachent, et les confondre conduit à ne traiter ni l'un
 * ni l'autre :
 *
 * <ul>
 *   <li>Les instruments normalisés sont sous licence et ne peuvent être <em>distribués</em> avec le
 *       produit. Cet obstacle-là ne se lève pas par du code.</li>
 *   <li>Rien ne dit, dans le système, d'où vient un questionnaire ni si l'établissement a le droit
 *       de s'en servir. Celui-là se lève, et c'est ce que porte cet objet.</li>
 * </ul>
 *
 * <p>La provenance appartient au <strong>questionnaire</strong>, non à chacune de ses versions : la
 * licence d'un instrument ne change pas d'une révision à l'autre, et la rattacher à la version
 * obligerait à la ressaisir — donc, tôt ou tard, à la ressaisir mal.
 *
 * <p>Le droit d'usage est <strong>imputé</strong> : qui l'a confirmé, et quand. Un simple drapeau
 * « autorisé » ne dit rien à un vérificateur, et personne ne se souvient six mois plus tard sur
 * quelle base la case a été cochée.
 */
public record ProvenanceQuestionnaire(
        String code,
        IdentifiantEtablissement etablissement,
        Licence licence,
        String source,
        String reference,
        String confirmePar,
        Instant confirmeA) {

    public ProvenanceQuestionnaire {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.provenance-porte-toujours-code-son-questionnaire",
                    "La provenance porte toujours le code de son questionnaire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.provenance-porte-toujours-son-etablissement",
                    "La provenance porte toujours son établissement.");
        }
        if (licence == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.regime-droits-obligatoire-savoir-declare", "Le régime de droits est obligatoire : ne pas savoir se déclare, et se "
                            + "distingue de « libre ».");
        }
        source = normaliser(source);
        reference = normaliser(reference);
        confirmePar = normaliser(confirmePar);

        if (licence == Licence.SOUS_LICENCE && source == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.instrument-sous-licence-nomme-son-detenteur-sans", "Un instrument sous licence nomme son détenteur : sans lui, le droit d'usage "
                            + "ne peut être ni vérifié ni renouvelé.");
        }
        // Un droit confirmé sans auteur ni date ne prouve rien : c'est l'imputation qui en fait une
        // pièce opposable, non la confirmation elle-même.
        if ((confirmePar == null) != (confirmeA == null)) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.droit-usage-confirme-porte-fois-verifie-quand", "Un droit d'usage confirmé porte à la fois qui l'a vérifié et quand.");
        }
    }

    /** Provenance d'un questionnaire rédigé sur place — le cas le plus courant. */
    public static ProvenanceQuestionnaire redigeSurPlace(String code,
                                                         IdentifiantEtablissement etablissement) {
        return new ProvenanceQuestionnaire(code, etablissement, Licence.LIBRE, null, null, null,
                null);
    }

    /** Confirme le droit d'usage, en l'imputant à qui l'a vérifié. */
    public ProvenanceQuestionnaire confirmerLeDroitDUsage(String verificateur, Instant maintenant) {
        if (verificateur == null || verificateur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.confirmation-droit-usage-toujours-imputable",
                    "La confirmation d'un droit d'usage est toujours imputable.");
        }
        if (maintenant == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.date-confirmation-obligatoire",
                    "La date de confirmation est obligatoire.");
        }
        return new ProvenanceQuestionnaire(code, etablissement, licence, source, reference,
                verificateur, maintenant);
    }

    /** Retire la confirmation — un droit expire, et l'instrument redevient impubliable. */
    public ProvenanceQuestionnaire retirerLeDroitDUsage() {
        return new ProvenanceQuestionnaire(code, etablissement, licence, source, reference, null,
                null);
    }

    public boolean droitDUsageConfirme() {
        return confirmePar != null;
    }

    /**
     * L'instrument peut-il être publié en l'état ?
     *
     * <p>Seule la licence engage : un régime à établir n'empêche pas de publier un questionnaire
     * qu'on a soi-même rédigé, il signale seulement qu'on ne l'a pas encore vérifié.
     */
    public boolean estPubliable() {
        return !licence.exigeUnDroitDUsage() || droitDUsageConfirme();
    }

    /** Refuse la publication d'un instrument sous licence dont le droit n'est pas acquis. */
    public void exigerPubliable() {
        if (!estPubliable()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.instrument-sous-licence-droit-usage-ete-confirme",
                    "« {{code}} » est un instrument sous licence de {{source}}, et son droit d'usage n'a pas été confirmé. Le publier engagerait l'établissement sur un instrument qu'il n'a pas le droit de présenter.",
                    ParametreDeRefus.texte("code", String.valueOf(code)),
                    ParametreDeRefus.texte("source", String.valueOf(source)));
        }
    }

    public Optional<String> sourceEventuelle() {
        return Optional.ofNullable(source);
    }

    public Optional<String> referenceEventuelle() {
        return Optional.ofNullable(reference);
    }

    private static String normaliser(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }
}
