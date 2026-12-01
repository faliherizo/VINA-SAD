package ca.vinaitsolution.telesoin.domain.usager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * L'appariement d'une évaluation du RSIPA à un usager de l'établissement (addenda 1, Q13; ADR-0177) : par son NAM ou
 * son identifiant source, <strong>jamais par son nom</strong>. Rien n'est deviné : dès que les identifiants se
 * contredisent, qu'un seul d'entre eux désigne quelqu'un, ou que le nom du fichier n'est pas celui de la fiche, la
 * ligne est ambiguë et attend qu'une personne désigne l'usager.
 */
final class AppariementRsipa {

    private AppariementRsipa() {
    }

    static IssueRsipa apparier(EvaluationRsipaLue evaluation, CandidatsRsipa candidats) {
        EvaluationRsipaLue.Identification identification = evaluation.identification();
        Optional<UsagerApparie> parNam = identification.nam().flatMap(candidats::duNam);
        List<UsagerApparie> parIdentifiant = identification.identifiantSource().map(candidats::deLIdentifiant)
                .orElse(List.of());
        List<UsagerApparie> tous = new ArrayList<>(parIdentifiant);
        parNam.filter(usager -> !tous.contains(usager)).ifPresent(usager -> tous.addFirst(usager));
        if (tous.isEmpty()) {
            return IssueRsipa.rejetee(MotifRsipa.USAGER_INCONNU);
        }
        boolean unIdentifiantSansPersonne = identification.nam().isPresent() && parNam.isEmpty()
                || identification.identifiantSource().isPresent() && parIdentifiant.isEmpty();
        if (tous.size() > 1 || unIdentifiantSansPersonne) {
            return IssueRsipa.ambigue(tous, MotifRsipa.IDENTIFIANTS_DISCORDANTS);
        }
        UsagerApparie usager = tous.getFirst();
        if (identification.nom().filter(nom -> !usager.porteLeNom(nom)).isPresent()) {
            return IssueRsipa.ambigue(tous, MotifRsipa.NOM_DISCORDANT);
        }
        return IssueRsipa.aVerser(usager);
    }
}
