package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.FichesParNaissance;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des fiches nées tel jour (US-650), cloisonné par établissement : la concordance d'une demande d'accès
 * n'en lit que la date, puis compare les noms au domaine.
 */
@Repository
public class FichesParNaissanceJpa implements FichesParNaissance {

    private final DemandesDAccesAuPortailRepository.FichesParNaissanceRepository fiches;

    public FichesParNaissanceJpa(DemandesDAccesAuPortailRepository.FichesParNaissanceRepository fiches) {
        this.fiches = fiches;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Usager> neesLe(IdentifiantEtablissement etablissement, LocalDate dateDeNaissance) {
        return fiches.findByEtablissementAndDateDeNaissance(etablissement.code(), dateDeNaissance).stream()
                .map(DepotUsagersJpa::versDomaine).toList();
    }
}
