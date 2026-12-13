package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions enveloppées du sel de pseudonymisation (Devis 16.10, ADR-0101, Liquibase 142; ADR-0229), en ajout seul. La
 * base ne contient que l'enveloppe : le sel ne se lit qu'au coffre, par la clé maîtresse de l'établissement.
 */
@Repository
public class DepotSelsEnveloppesJpa implements DepotSelsEnveloppes {

    private final SelsEnveloppesRepository sels;

    public DepotSelsEnveloppesJpa(SelsEnveloppesRepository sels) {
        this.sels = sels;
    }

    /**
     * Sous le verrou de l'établissement, deux créations concurrentes de la même version se suivent : la seconde trouve
     * la première, rend faux, et n'écrit rien — sans heurter la clé primaire, donc sans erreur au journal.
     */
    @Override
    @Transactional
    public boolean ajouterSiAbsente(SelEnveloppe sel) {
        sels.verrouillerLEtablissement(sel.etablissement().code());
        SelEnveloppeJpa ligne = SelEnveloppeJpa.de(sel);
        if (sels.existsById(ligne.getId())) {
            return false;
        }
        sels.save(ligne);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SelEnveloppe> versions(IdentifiantEtablissement etablissement) {
        return sels.findByEtablissementOrderByVersionAsc(etablissement.code()).stream()
                .map(SelEnveloppeJpa::versDomaine).toList();
    }
}
