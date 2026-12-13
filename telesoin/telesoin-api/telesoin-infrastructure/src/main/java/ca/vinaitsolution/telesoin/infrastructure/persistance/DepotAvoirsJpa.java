package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturationusagers.Avoir;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotAvoirs;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EmissionConcurrente;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des avoirs (US-630) : en ajout seul. Deux émissions simultanées prennent le même numéro; la
 * contrainte d'unicité (établissement, mois, numéro) refuse la seconde, qui doit relire les avoirs et recommencer.
 */
@Repository
public class DepotAvoirsJpa implements DepotAvoirs {

    private final FacturationDesUsagersRepositories.AvoirsRepository avoirs;

    public DepotAvoirsJpa(FacturationDesUsagersRepositories.AvoirsRepository avoirs) {
        this.avoirs = avoirs;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Avoir> du(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        return avoirs.findByEtablissementAndMoisCorrigeOrderByNumeroAsc(etablissement.code(), mois.toString())
                .stream().map(DepotAvoirsJpa::avoir).toList();
    }

    @Override
    @Transactional
    public void ajouter(Avoir avoir) {
        AvoirDeFacturationJpa ligne = new AvoirDeFacturationJpa();
        ligne.setIdentifiant(avoir.identifiant());
        ligne.setEtablissement(avoir.etablissement().code());
        ligne.setMoisCorrige(avoir.moisCorrige().toString());
        ligne.setNumero(avoir.numero());
        ligne.setMontant(avoir.montant().valeur());
        ligne.setMotif(avoir.motif());
        ligne.setEmisLe(avoir.emisLe());
        ligne.setEmisPar(avoir.emisPar());
        try {
            avoirs.saveAndFlush(ligne);
        } catch (DataIntegrityViolationException numeroPris) {
            throw new EmissionConcurrente();
        }
    }

    private static Avoir avoir(AvoirDeFacturationJpa ligne) {
        return new Avoir(ligne.getIdentifiant(), new IdentifiantEtablissement(ligne.getEtablissement()),
                MoisDeFacturation.de(ligne.getMoisCorrige()), ligne.getNumero(), new Montant(ligne.getMontant()),
                ligne.getMotif(), ligne.getEmisLe(), ligne.getEmisPar());
    }
}
