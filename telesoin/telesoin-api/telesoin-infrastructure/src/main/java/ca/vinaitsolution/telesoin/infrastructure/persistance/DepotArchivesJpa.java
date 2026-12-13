package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des dossiers archivés (Liquibase 132 et 186; ADR-0092, ADR-0138; ADR-0229), en ajout seul : ce dépôt n'écrit
 * que des insertions, et la base refuse toute modification ou suppression hors des destructions consignées.
 */
@Repository
public class DepotArchivesJpa implements DepotArchives {

    private final ArchivesRepository archives;

    public DepotArchivesJpa(ArchivesRepository archives) {
        this.archives = archives;
    }

    /**
     * Un dossier déjà archivé est un refus métier, reconnu par lecture avant d'écrire (aucune clé heurtée, donc aucune
     * erreur au journal du SGBD); seuls deux archivages simultanés du même dossier heurtent l'unicité, traduite de même.
     */
    @Override
    @Transactional
    public void archiver(DossierArchive archive) {
        String etablissement = archive.consignation().etablissement().code();
        if (archives.existsByEtablissementAndUsagerId(etablissement, archive.usager())) {
            throw dejaArchive();
        }
        try {
            archives.saveAndFlush(DossierArchiveJpa.de(archive));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw dejaArchive();
        }
    }

    private static RegleMetierViolee dejaArchive() {
        return new RegleMetierViolee("refus.infrastructure.conservation.dossier-usager-deja-archive",
                "Le dossier de cet usager est déjà archivé.");
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DossierArchive> de(IdentifiantEtablissement etablissement, UUID usager) {
        return archives.findByEtablissementAndUsagerId(etablissement.code(), usager).map(DossierArchiveJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DossierArchive> de(IdentifiantEtablissement etablissement) {
        return archives.findByEtablissementOrderByArchiveLeDescIdentifiantAsc(etablissement.code()).stream()
                .map(DossierArchiveJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return archives.existsByEtablissementAndUsagerId(etablissement.code(), usager.valeur());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
        return archives.usagersArchives(etablissement.code()).stream().map(IdentifiantUsager::new)
                .collect(Collectors.toUnmodifiableSet());
    }
}
