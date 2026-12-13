package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suivi des fins de contrat (FONC-S05; ADR-0229), en ajout seul : chaque fait s'inscrit s'il manque, et une ligne déjà
 * présente n'est jamais réécrite.
 */
@Repository
public class DepotFinsDeContratJpa implements DepotFinsDeContrat {

    private final FinsDeContratRepository fins;
    private final RemisesDeFinDeContratRepository remises;
    private final AccusesDeFinDeContratRepository accuses;

    public DepotFinsDeContratJpa(FinsDeContratRepository fins, RemisesDeFinDeContratRepository remises,
                                 AccusesDeFinDeContratRepository accuses) {
        this.fins = fins;
        this.remises = remises;
        this.accuses = accuses;
    }

    /**
     * Sous le verrou de l'établissement, deux enregistrements simultanés se suivent : le second trouve les faits du
     * premier et n'écrit que ceux qui manquent encore, sans heurter de clé, donc sans erreur au journal du SGBD. Un
     * fait déjà inscrit garde sa première version.
     */
    @Override
    @Transactional
    public void enregistrer(FinDeContrat fin) {
        String code = fin.etablissement().code();
        fins.verrouillerLEtablissement(code);
        if (!fins.existsById(code)) {
            fins.saveAndFlush(FinDeContratJpa.de(fin));
        }
        fin.remise().filter(remise -> !remises.existsById(code))
                .ifPresent(remise -> remises.saveAndFlush(RemiseDeFinDeContratJpa.de(code, remise)));
        fin.accuse().filter(accuse -> !accuses.existsById(code))
                .ifPresent(accuse -> accuses.saveAndFlush(AccuseDeFinDeContratJpa.de(code, accuse)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FinDeContrat> de(IdentifiantEtablissement etablissement) {
        String code = etablissement.code();
        return fins.findById(code).map(fin -> fin.versDomaine(
                remises.findById(code).map(RemiseDeFinDeContratJpa::versDomaine),
                accuses.findById(code).map(AccuseDeFinDeContratJpa::versDomaine)));
    }
}
