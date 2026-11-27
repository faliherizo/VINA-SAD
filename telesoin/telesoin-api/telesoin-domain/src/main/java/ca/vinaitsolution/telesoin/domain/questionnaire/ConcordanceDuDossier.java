package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * La valeur du dossier sur laquelle une saisie hors ligne s'est appuyée doit être encore celle du dossier (critère 6.8,
 * ADR-0143).
 *
 * <p>Pendant la visite, l'appareil a prérempli une question de la valeur lue au paquet — une allergie, un téléphone,
 * une date de naissance. Si le dossier a changé depuis et que l'intervenante a gardé la valeur emportée, la fiche
 * consignerait une donnée périmée comme si elle venait d'être constatée : la saisie est donc refusée au rejeu, et la
 * synchronisation la garde en conflit, avec ses réponses, pour qu'une personne la revoie — la même mécanique que
 * {@link ConcordanceDesCalculs}.
 *
 * <p>Une réponse que l'intervenante a modifiée est la sienne : la provenance tombe (comme pour
 * {@link OrigineDuPreremplissage}), et il n'y a pas d'écart à signaler. Seules comptent les questions que la version
 * déclare préremplies : l'appareil ne peut pas faire comparer autre chose.
 *
 * @param emportees les valeurs que l'appareil a emportées, par code de question
 * @param courantes les valeurs du dossier relues au rejeu, par code de question; une absente a été retirée du dossier
 * @param fuseau    fuseau de l'établissement, où se cite le jour de la lecture
 */
public record ConcordanceDuDossier(Map<String, ValeurDuDossierEmportee> emportees,
                                   Map<String, OrigineDuPreremplissage> courantes, ZoneId fuseau) {

    public ConcordanceDuDossier {
        emportees = emportees == null ? Map.of() : Map.copyOf(emportees);
        courantes = courantes == null ? Map.of() : Map.copyOf(courantes);
        Objects.requireNonNull(fuseau, "Le fuseau de l'établissement est connu.");
    }

    /**
     * @param retenues les réponses que le serveur a retenues après évaluation
     * @throws RegleMetierViolee à la première question, dans l'ordre des codes, dont la valeur reprise a changé au dossier
     */
    public void exiger(VersionQuestionnaire version, Map<String, String> retenues) {
        new TreeMap<>(emportees).forEach((code, emportee) -> {
            if (estPreremplie(version, code) && estReprise(emportee, retenues.get(code))) {
                exigerInchangee(code, emportee);
            }
        });
    }

    private static boolean estPreremplie(VersionQuestionnaire version, String code) {
        return version.question(code).flatMap(question -> question.proprietes().sourceEventuelle()).isPresent();
    }

    private static boolean estReprise(ValeurDuDossierEmportee emportee, String reponse) {
        return reponse != null && reponse.trim().equals(emportee.valeur().trim());
    }

    private void exigerInchangee(String code, ValeurDuDossierEmportee emportee) {
        OrigineDuPreremplissage courante = courantes.get(code);
        LocalDate lueLe = LocalDate.ofInstant(emportee.lueA(), fuseau);
        if (courante == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.valeur-du-dossier-retiree",
                    "« {{cle}} » reprend la valeur du dossier au {{jour}} (« {{emportee}} »), qui n'y figure plus : la "
                            + "saisie est gardée en conflit pour être revue.",
                    ParametreDeRefus.texte("cle", code), ParametreDeRefus.jour("jour", lueLe),
                    ParametreDeRefus.texte("emportee", emportee.valeur()));
        }
        if (!courante.valeurLue().trim().equals(emportee.valeur().trim())) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.valeur-du-dossier-changee",
                    "« {{cle}} » reprend la valeur du dossier au {{jour}} (« {{emportee}} »), qui est maintenant "
                            + "« {{courante}} » : la saisie est gardée en conflit pour être revue.",
                    ParametreDeRefus.texte("cle", code), ParametreDeRefus.jour("jour", lueLe),
                    ParametreDeRefus.texte("emportee", emportee.valeur()),
                    ParametreDeRefus.texte("courante", courante.valeurLue()));
        }
    }
}
