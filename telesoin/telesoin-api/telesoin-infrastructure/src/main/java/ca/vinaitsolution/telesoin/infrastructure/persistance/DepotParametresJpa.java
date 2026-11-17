package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA de l'historique des paramètres (DYN-05) : ajout seul. */
@Repository
public class DepotParametresJpa implements DepotParametres {

    private final Repositories.ParametreEtablissementRepository lignes;

    public DepotParametresJpa(Repositories.ParametreEtablissementRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
        return lignes.findByEtablissementAndModuleCle(etablissement.code(), module.valeur()).stream()
                .map(ligne -> new ValeurDeParametre(module, ligne.cle(), ligne.valeur(), ligne.effectifDu(),
                        ligne.auteur(), ligne.saisieA()))
                .toList();
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur) {
        lignes.save(new ParametreEtablissementJpa(etablissement.code(), valeur.module().valeur(), valeur.cle(),
                valeur.saisieA(), valeur.valeur(), valeur.effectifDu(), valeur.auteur()));
    }
}
