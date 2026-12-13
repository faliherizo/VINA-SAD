package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions du format d'import du RSIPA (addenda 1, Q13; Liquibase 220; ADR-0177; ADR-0229). Une version s'insère et ne
 * se réécrit jamais; la clé (établissement, version) refuse deux descriptions du même numéro, même concurrentes.
 */
@Repository
public class DepotFormatsRsipaJpa implements DepotFormatsRsipa {

    private final FormatsImportRsipaRepository formats;

    public DepotFormatsRsipaJpa(FormatsImportRsipaRepository formats) {
        this.formats = formats;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FormatDImportRsipa> versions(ContexteAutorisation contexte) {
        return formats.findByEtablissementOrderByVersionAsc(contexte.etablissement().code()).stream()
                .map(FormatImportRsipaJpa::versDomaine).toList();
    }

    /**
     * Une version déjà décrite est refusée par une lecture de sa clé, sans tentative d'insertion; deux descriptions
     * simultanées du même numéro passent la lecture ensemble, et la clé refuse la seconde : refus métier dans les deux
     * cas. Tout autre refus de la base (contrainte de vérification) reste une erreur de programmation.
     */
    @Override
    @Transactional
    public void declarer(ContexteAutorisation contexte, FormatDImportRsipa format) {
        FormatImportRsipaJpa ligne = FormatImportRsipaJpa.de(contexte.etablissement(), format);
        if (formats.existsById(ligne.getId())) {
            throw dejaDecrite();
        }
        try {
            formats.saveAndFlush(ligne);
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw dejaDecrite();
        }
    }

    private static RegleMetierViolee dejaDecrite() {
        return new RegleMetierViolee("refus.domaine.usager.rsipa-format-version-deja-declaree",
                "Cette version du format est déjà décrite : relisez le format en vigueur.");
    }
}
