package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.List;

/**
 * Ce qu'un export rédige (US-630, ADR-0250) : un relevé, son détail s'il est destiné à l'établissement, et la langue.
 *
 * <p>Deux fabriques, deux publics. L'exploitation de la plateforme n'appelle que {@link #auxTotaux} — un essai
 * d'architecture le vérifie —, si bien qu'un export qu'elle reçoit n'a jamais de ligne.
 */
public record ReleveARediger(VueDuReleve releve, List<VueDeLigne> lignes, boolean detaille, LangueDeLibelle langue) {

    public ReleveARediger {
        lignes = List.copyOf(lignes);
    }

    public static ReleveARediger auxTotaux(VueDuReleve releve, LangueDeLibelle langue) {
        return new ReleveARediger(releve, List.of(), false, langue);
    }

    public static ReleveARediger detaille(VueDuReleve releve, List<VueDeLigne> lignes, LangueDeLibelle langue) {
        return new ReleveARediger(releve, lignes, true, langue);
    }

    /** Le nom de fichier proposé, sans extension : établissement et mois. */
    public String nomDeBase() {
        return "releve-" + releve.totaux().etablissement() + "-" + releve.totaux().mois()
                + (detaille ? "-detail" : "-totaux");
    }
}
