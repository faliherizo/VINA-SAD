package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inventaire des accès locaux autorisés (Liquibase 072; ADR-0025, ADR-0229).
 *
 * <p>Rien ne s'y efface (FONC-T02) : un retrait se date et se signe; une nouvelle autorisation du
 * même compte remplace la ligne, et chaque geste reste au journal ({@code ADMINISTRER_LES_ACCES_LOCAUX}).
 */
@Repository
public class DepotAccesLocauxJpa implements DepotAccesLocaux {

    private final AccesLocauxAutorisesRepository acces;

    public DepotAccesLocauxJpa(AccesLocauxAutorisesRepository acces) {
        this.acces = acces;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccesLocalAutorise> de(IdentifiantEtablissement etablissement, String compte) {
        return acces.findByEtablissementAndCompteAndRetireLeIsNull(etablissement.code(), compte)
                .map(AccesLocalAutoriseJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesLocalAutorise> deLEtablissement(IdentifiantEtablissement etablissement) {
        return acces.findByEtablissementAndRetireLeIsNullOrderByCompteAsc(etablissement.code()).stream()
                .map(AccesLocalAutoriseJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void enregistrer(AccesLocalAutorise autorise) {
        AccesLocalAutoriseJpa ligne = acces.findById(
                        new AccesLocalAutoriseJpa.Cle(autorise.etablissement().code(), autorise.compte()))
                .orElseGet(() -> AccesLocalAutoriseJpa.du(autorise.etablissement(), autorise.compte()));
        acces.save(ligne.autoriser(autorise));
    }

    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, String compte, String retirePar, Instant retireLe) {
        acces.retirer(etablissement.code(), compte, retirePar, retireLe);
    }
}
