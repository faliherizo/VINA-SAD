package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.EssaiDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.MiseEnVigueurDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.RegistreDesFormats;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des formats d'import des factures (critère 9.1; ADR-0110, Liquibase 146; ADR-0229) : versions,
 * essais et mises en vigueur, en ajout seul, que la base garantit. La description est un document JSON, relu par le
 * domaine, qui le valide à nouveau.
 */
@Repository
public class DepotFormatsDeFactureJpa implements DepotFormatsDeFacture {

    private final FormatsDeFactureRepository versions;
    private final EssaisDeFormatsRepository essais;
    private final MisesEnVigueurDeFormatsRepository misesEnVigueur;

    public DepotFormatsDeFactureJpa(FormatsDeFactureRepository versions, EssaisDeFormatsRepository essais,
                                    MisesEnVigueurDeFormatsRepository misesEnVigueur) {
        this.versions = versions;
        this.essais = essais;
        this.misesEnVigueur = misesEnVigueur;
    }

    @Override
    @Transactional(readOnly = true)
    public RegistreDesFormats registre(ContexteAutorisation contexte) {
        String etablissement = contexte.etablissement().code();
        return new RegistreDesFormats(
                versions.findByEtablissementOrderByCreeLeAscNumeroAsc(etablissement).stream()
                        .map(FormatDeFactureJpa::versDomaine).toList(),
                essais.findByEtablissementOrderByLeAsc(etablissement).stream().map(EssaiDeFormatJpa::versDomaine)
                        .toList(),
                misesEnVigueur.findByEtablissementOrderByLeAscRangAsc(etablissement).stream()
                        .map(MiseEnVigueurDeFormatJpa::versDomaine).toList());
    }

    @Override
    @Transactional
    public void enregistrer(FormatDeFacture version) {
        versions.saveAndFlush(FormatDeFactureJpa.de(version));
    }

    @Override
    @Transactional
    public void consigner(IdentifiantEtablissement etablissement, EssaiDeFormat essai) {
        essais.saveAndFlush(EssaiDeFormatJpa.de(etablissement, essai));
    }

    @Override
    @Transactional
    public void consigner(IdentifiantEtablissement etablissement, MiseEnVigueurDeFormat miseEnVigueur) {
        misesEnVigueur.saveAndFlush(MiseEnVigueurDeFormatJpa.de(etablissement, miseEnVigueur));
    }
}
