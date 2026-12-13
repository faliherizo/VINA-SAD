package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Billetterie du soutien (Liquibase 145; ADR-0105, ADR-0229, ADR-0258) : une ligne par demande, son historique en
 * ajout seul, et les numéros de référence réservés par {@link CompteurDeBilletsJdbc}, seul à écrire du SQL (couche
 * SQL par SGBD) parce que son incrément atomique en est le contrat.
 *
 * <p>Un fait porte son rang dans l'historique. Un fait déjà consigné (même identifiant) n'est pas réécrit; un geste
 * fait sur un état périmé trouve son rang pris et est refusé, plutôt que de s'écrire sur un état qu'il n'a pas lu.
 * Les deux se décident par une lecture préalable : aucune clé n'est heurtée hors d'une vraie course, que l'unicité
 * (demande, rang) tranche alors.
 *
 * <p>Une demande de la supervision n'a pas d'établissement : elle est commune, lisible sous la sécurité au niveau des
 * lignes, mais ne s'écrit que hors cloisonnement — sous le motif {@link MotifDeContournement#EXPLOITATION}, celui du
 * soutien de la plateforme (ADR-0090).
 */
@Repository
public class BilletterieJpa implements Billetterie, SuiviDesBillets {

    /* Identifiants liés par requête : loin de la limite de 2 100 paramètres de SQL Server. */
    static final int BILLETS_PAR_LECTURE = 1_000;

    private final BilletsDeSoutienRepository billets;
    private final EvenementsDeBilletRepository faits;
    private final CompteurDeBilletsJdbc compteur;
    private final CloisonnementDeLaBase cloisonnement;

    public BilletterieJpa(BilletsDeSoutienRepository billets, EvenementsDeBilletRepository faits,
                          CompteurDeBilletsJdbc compteur, CloisonnementDeLaBase cloisonnement) {
        this.billets = billets;
        this.faits = faits;
        this.compteur = compteur;
        this.cloisonnement = cloisonnement;
    }

    @Override
    @Transactional
    public NumeroDeReference reserverUnNumero(int annee) {
        return compteur.reserver(annee);
    }

    @Override
    @Transactional
    public void ouvrir(BilletDeSoutien billet) {
        ecrire(billet, () -> {
            if (billets.existsById(billet.identifiant()) || billets.existsByNumero(billet.numero().valeur())) {
                throw new RegleMetierViolee("refus.infrastructure.billetterie.demande-ou-numero-deja-consigne",
                        "Cette demande, ou son numéro, est déjà consignée.");
            }
            billets.saveAndFlush(BilletDeSoutienJpa.de(billet));
            List<EvenementDuBillet> historique = billet.evenements();
            List<EvenementDeBilletJpa> lignes = new ArrayList<>(historique.size());
            for (int rang = 0; rang < historique.size(); rang++) {
                lignes.add(EvenementDeBilletJpa.de(billet, historique.get(rang), rang));
            }
            faits.saveAllAndFlush(lignes);
        });
    }

    @Override
    @Transactional
    public void consigner(BilletDeSoutien billet) {
        ecrire(billet, () -> {
            EvenementDuBillet dernier = billet.dernier();
            int rang = billet.evenements().size() - 1;
            if (faits.existsById(dernier.identifiant())) {
                return;
            }
            if (faits.existsByBilletAndRang(billet.identifiant(), rang)) {
                throw new RegleMetierViolee("refus.infrastructure.billetterie.demande-changee-depuis-sa-lecture",
                        "Cette demande a changé depuis sa lecture : relisez-la avant d'y revenir.");
            }
            faits.saveAndFlush(EvenementDeBilletJpa.de(billet, dernier, rang));
        });
    }

    /* Une demande de la supervision, commune, ne s'écrit que hors cloisonnement, sous le motif nommé. */
    private void ecrire(BilletDeSoutien billet, Runnable ecriture) {
        if (billet.etablissement().isPresent()) {
            ecriture.run();
            return;
        }
        cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> {
            ecriture.run();
            return null;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BilletDeSoutien> billet(UUID identifiant) {
        return completer(billets.findById(identifiant).stream().toList()).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> ouvertesPourLAlerte(EmpreinteDAlerte empreinte) {
        return completer(billets.findByIncidentEmpreinteOrderByOuvertADescNumeroDesc(empreinte.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> de(IdentifiantEtablissement etablissement) {
        return completer(billets.findByEtablissementOrderByOuvertADescNumeroDesc(etablissement.code()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> nonFermees() {
        return completer(billets.nonFermees());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> ouvertesPendant(FenetreTemporelle periode) {
        return completer(billets.findByOuvertABetweenOrderByOuvertADescNumeroDesc(periode.debut(), periode.fin()));
    }

    /* L'historique de chaque demande, lu par lots d'identifiants, dans l'ordre des rangs. */
    private List<BilletDeSoutien> completer(List<BilletDeSoutienJpa> lignes) {
        Map<UUID, List<EvenementDuBillet>> historiques = new LinkedHashMap<>();
        lignes.forEach(ligne -> historiques.put(ligne.getId(), new ArrayList<>()));
        List<UUID> identifiants = List.copyOf(historiques.keySet());
        for (int debut = 0; debut < identifiants.size(); debut += BILLETS_PAR_LECTURE) {
            List<UUID> lot = identifiants.subList(debut, Math.min(debut + BILLETS_PAR_LECTURE, identifiants.size()));
            faits.findByBilletInOrderByBilletAscRangAsc(lot)
                    .forEach(fait -> historiques.get(fait.billet()).add(fait.versDomaine()));
        }
        return lignes.stream().map(ligne -> ligne.versDomaine(historiques.get(ligne.getId()))).toList();
    }
}
