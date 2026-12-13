package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.GrilleTarifaire;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des versions des grilles tarifaires et de leurs tarifs (critère 9.1, US-469, Liquibase 152;
 * ADR-0229), en ajout seul. Les tarifs passent par le port {@link DepotTarifs}, qui reste seul à écrire
 * {@code tarif_d_entente}; la version et ses inscriptions sont écrites dans la même transaction.
 */
@Repository
public class DepotGrillesTarifairesJpa implements DepotGrillesTarifaires {

    private final GrillesTarifairesRepository grilles;
    private final TarifsDeGrillesRepository inscriptions;
    private final DepotTarifs tarifs;

    public DepotGrillesTarifairesJpa(GrillesTarifairesRepository grilles, TarifsDeGrillesRepository inscriptions,
                                     DepotTarifs tarifs) {
        this.grilles = grilles;
        this.inscriptions = inscriptions;
        this.tarifs = tarifs;
    }

    @Override
    @Transactional
    public void mettreEnVigueur(GrilleTarifaire grille, List<Tarif> lesTarifs) {
        grilles.saveAndFlush(GrilleTarifaireJpa.de(grille));
        for (Tarif tarif : lesTarifs) {
            tarifs.ajouter(tarif);
            inscriptions.saveAndFlush(new TarifDeGrilleJpa(grille.etablissement(), grille.identifiant(),
                    tarif.identifiant()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrilleTarifaire> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return grilles.findByEtablissementAndPartenaireOrderByNumeroDesc(contexte.etablissement().code(), partenaire)
                .stream().map(GrilleTarifaireJpa::versDomaine).toList();
    }
}
