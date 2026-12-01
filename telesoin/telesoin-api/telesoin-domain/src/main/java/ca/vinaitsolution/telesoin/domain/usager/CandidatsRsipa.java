package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Les usagers de l'établissement que les identifiants d'un fichier du RSIPA désignent (ADR-0177), lus d'un seul coup
 * pour tout le fichier : par NAM, et par identifiant source du système que le format nomme.
 */
public record CandidatsRsipa(Map<NumeroAssuranceMaladie, UsagerApparie> parNam,
                             Map<String, List<UsagerApparie>> parIdentifiantSource) {

    public CandidatsRsipa {
        parNam = parNam == null ? Map.of() : Map.copyOf(parNam);
        parIdentifiantSource = parIdentifiantSource == null ? Map.of() : Map.copyOf(parIdentifiantSource);
    }

    Optional<UsagerApparie> duNam(NumeroAssuranceMaladie nam) {
        return Optional.ofNullable(parNam.get(nam));
    }

    List<UsagerApparie> deLIdentifiant(String identifiant) {
        return parIdentifiantSource.getOrDefault(identifiant, List.of());
    }
}
