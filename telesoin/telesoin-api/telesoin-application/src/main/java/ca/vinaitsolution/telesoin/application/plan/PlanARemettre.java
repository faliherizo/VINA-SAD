package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueVersion;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/**
 * Ce que porte le plan remis à l'usager (addenda 1, Q19; ADR-0179) : à qui il est remis, quel plan, la version remise
 * et sa situation ce jour-là, et la remise elle-même — langue, instant au fuseau de l'établissement, compte qui l'a
 * produite.
 *
 * @param version   la version remise, ses éléments tels qu'ils ont été arrêtés
 * @param situation sa situation le jour de la remise : une version remplacée ou à venir le dit sur le document
 */
public record PlanARemettre(Destinataire destinataire, Designation designation, VueVersion version,
                            SituationDeLaVersion situation, Remise remise) {

    /** L'usager à qui le plan est remis. */
    public record Destinataire(String nom, String prenom, LocalDate dateDeNaissance) {
    }

    /** Le plan : l'établissement qui le tient, son type dans la langue de la remise, son titre. */
    public record Designation(String etablissement, String type, String titre) {
    }

    /** La remise : langue du document, instant au fuseau de l'établissement, compte qui l'a produite. */
    public record Remise(LangueDeLibelle langue, ZonedDateTime le, String par) {
    }
}
