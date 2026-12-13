package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.Set;

/**
 * Ce qu'une fusion de dossiers fait aux comptes d'usager (critère 19.7, US-647, ADR-0244) : une personne, un compte
 * vivant. Seuls comptent les comptes d'usager actifs; leur identité métier est l'UUID d'une fiche.
 *
 * <ul>
 *   <li>le côté conservé n'a aucun compte : ceux du côté versé demeurent, <strong>redirigés</strong> — leur session
 *       s'ouvrira au dossier conservé;</li>
 *   <li>le côté conservé en a un : ceux du côté versé sont <strong>suspendus</strong>, et ceux du côté conservé
 *       sont avisés de la suspension de l'autre compte.</li>
 * </ul>
 *
 * @param aSuspendre les comptes du côté versé à suspendre
 * @param rediriges  les comptes du côté versé qui suivront le dossier conservé
 * @param conserves  les comptes du côté conservé à aviser de la suspension
 */
public record ComptesAuxDossiersFusionnes(List<CompteUtilisateur> aSuspendre, List<CompteUtilisateur> rediriges,
                                          List<CompteUtilisateur> conserves) {

    /**
     * Les deux côtés d'une fusion, en identités métier : le dossier conservé et ceux qui y étaient déjà versés; le
     * dossier versé et ceux qui y étaient déjà versés.
     */
    public record Cotes(Set<String> conserve, Set<String> verse) {

        public Cotes {
            conserve = Set.copyOf(conserve);
            verse = Set.copyOf(verse);
        }
    }

    public ComptesAuxDossiersFusionnes {
        aSuspendre = List.copyOf(aSuspendre);
        rediriges = List.copyOf(rediriges);
        conserves = List.copyOf(conserves);
    }

    /** Répartit les comptes de l'établissement entre les deux côtés de la fusion. */
    public static ComptesAuxDossiersFusionnes repartir(Cotes cotes, List<CompteUtilisateur> comptes) {
        List<CompteUtilisateur> conserves = dUsagerActifs(comptes, cotes.conserve());
        List<CompteUtilisateur> verses = dUsagerActifs(comptes, cotes.verse());
        return conserves.isEmpty() ? new ComptesAuxDossiersFusionnes(List.of(), verses, List.of())
                : new ComptesAuxDossiersFusionnes(verses, List.of(), verses.isEmpty() ? List.of() : conserves);
    }

    private static List<CompteUtilisateur> dUsagerActifs(List<CompteUtilisateur> comptes, Set<String> dossiers) {
        return comptes.stream().filter(CompteUtilisateur::estActif)
                .filter(compte -> compte.roles().contains(Role.ROLE_TS_USAGER))
                .filter(compte -> dossiers.contains(compte.identifiantMetier())).toList();
    }
}
