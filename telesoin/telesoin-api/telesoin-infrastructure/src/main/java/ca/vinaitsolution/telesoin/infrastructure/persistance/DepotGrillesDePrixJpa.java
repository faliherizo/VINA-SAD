package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EmissionConcurrente;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ItemDuBordereau;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PrixDeLItem;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des grilles de prix (US-630) : une version et ses prix, ajoutés ensemble, jamais réécrits. */
@Repository
public class DepotGrillesDePrixJpa implements DepotGrillesDePrix {

    private final FacturationDesUsagersRepositories.GrillesDePrixRepository grilles;
    private final FacturationDesUsagersRepositories.PrixDesGrillesRepository prix;

    public DepotGrillesDePrixJpa(FacturationDesUsagersRepositories.GrillesDePrixRepository grilles,
                                 FacturationDesUsagersRepositories.PrixDesGrillesRepository prix) {
        this.grilles = grilles;
        this.prix = prix;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GrilleDePrix> enVigueur(IdentifiantEtablissement etablissement) {
        return grilles.findByEtablissementOrderByVersionDesc(etablissement.code()).stream().findFirst()
                .map(this::grille);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GrilleDePrix> version(IdentifiantEtablissement etablissement, int version) {
        return grilles.findByEtablissementAndVersion(etablissement.code(), version).map(this::grille);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrilleDePrix> versions(IdentifiantEtablissement etablissement) {
        return grilles.findByEtablissementOrderByVersionDesc(etablissement.code()).stream().map(this::grille)
                .toList();
    }

    @Override
    @Transactional
    public void ajouter(GrilleDePrix grille) {
        GrilleDePrixUsagersJpa ligne = new GrilleDePrixUsagersJpa();
        ligne.setIdentifiant(UUID.randomUUID());
        ligne.setEtablissement(grille.etablissement().code());
        ligne.setVersion(grille.version());
        ligne.setModele(grille.modele().name());
        ligne.setSeuilDAlerte(grille.seuilDAlerte());
        ligne.setSaisieLe(grille.saisieLe());
        ligne.setSaisiePar(grille.saisiePar());
        try {
            grilles.saveAndFlush(ligne);
        } catch (DataIntegrityViolationException versionPrise) {
            throw new EmissionConcurrente();
        }
        prix.saveAll(grille.prix().stream().map(unPrix -> prix(grille, unPrix)).toList());
    }

    private static PrixDeLaGrilleUsagersJpa prix(GrilleDePrix grille, PrixDeLItem unPrix) {
        PrixDeLaGrilleUsagersJpa ligne = new PrixDeLaGrilleUsagersJpa();
        ligne.setIdentifiant(UUID.randomUUID());
        ligne.setEtablissement(grille.etablissement().code());
        ligne.setVersion(grille.version());
        ligne.setItem(unPrix.item().numero());
        ligne.setAnnee(unPrix.annee());
        ligne.setCoutUnitaireAnnuel(unPrix.coutUnitaireAnnuel().valeur());
        ligne.setVolume(unPrix.volume());
        return ligne;
    }

    private GrilleDePrix grille(GrilleDePrixUsagersJpa ligne) {
        List<PrixDeLItem> prixDeLaVersion = prix
                .findByEtablissementAndVersionOrderByItemAscAnneeAsc(ligne.getEtablissement(), ligne.getVersion())
                .stream().map(unPrix -> new PrixDeLItem(item(unPrix.getItem()), unPrix.getAnnee(),
                        new Montant(unPrix.getCoutUnitaireAnnuel()), unPrix.getVolume())).toList();
        return new GrilleDePrix(new IdentifiantEtablissement(ligne.getEtablissement()), ligne.getVersion(),
                ModeleDeLicence.valueOf(ligne.getModele()), prixDeLaVersion, ligne.getSeuilDAlerte(),
                ligne.getSaisieLe(), ligne.getSaisiePar());
    }

    private static ItemDuBordereau item(int numero) {
        return Arrays.stream(ItemDuBordereau.values()).filter(item -> item.numero() == numero).findFirst()
                .orElseThrow();
    }
}
