package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Rapports des imports de démarrage exécutés (critère 19.13, ADR-0128, Liquibase 170; ADR-0229), en ajout seul. */
@Repository
public class DepotRapportsDeDemarrageJpa implements DepotRapportsDeDemarrage {

    private final ImportsDeDemarrageRepository imports;
    private final LignesDImportDeDemarrageRepository lignes;

    public DepotRapportsDeDemarrageJpa(ImportsDeDemarrageRepository imports, LignesDImportDeDemarrageRepository lignes) {
        this.imports = imports;
        this.lignes = lignes;
    }

    @Override
    @Transactional
    public void enregistrer(RapportDeDemarrage rapport) {
        imports.saveAndFlush(ImportDeDemarrageJpa.de(rapport));
        lignes.saveAll(rapport.lignes().stream().map(ligne -> LigneDImportDeDemarrageJpa.de(rapport, ligne)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Resume> recents(ContexteAutorisation contexte, int limite) {
        return imports.findByEtablissementOrderByExecuteLeDescIdentifiantAsc(contexte.etablissement().code(),
                PageRequest.ofSize(limite)).stream().map(ImportDeDemarrageJpa::resume).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RapportDeDemarrage> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        String etablissement = contexte.etablissement().code();
        return imports.findByIdentifiantAndEtablissement(identifiant, etablissement).map(ImportDeDemarrageJpa::resume)
                .map(resume -> new RapportDeDemarrage(resume.identifiant(), contexte.etablissement(), resume.auteur(),
                        resume.le(), resume.nomFichier(), resume.empreinte(), false,
                        lignes.findByEtablissementAndImportIdOrderByNumeroAsc(etablissement, identifiant).stream()
                                .map(LigneDImportDeDemarrageJpa::versDomaine).toList()));
    }
}
