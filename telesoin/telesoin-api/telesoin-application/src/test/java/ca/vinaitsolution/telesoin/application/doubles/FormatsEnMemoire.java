package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.EssaiDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.MiseEnVigueurDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.RegistreDesFormats;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.List;

/** Les formats de facture en mémoire, en ajout seul (ADR-0110). */
public class FormatsEnMemoire implements DepotFormatsDeFacture {

    private final List<FormatDeFacture> versions = new ArrayList<>();
    private final List<EssaiDeFormat> essais = new ArrayList<>();
    private final List<MiseEnVigueurDeFormat> misesEnVigueur = new ArrayList<>();

    @Override
    public RegistreDesFormats registre(ContexteAutorisation contexte) {
        return new RegistreDesFormats(versions, essais, misesEnVigueur);
    }

    @Override
    public void enregistrer(FormatDeFacture version) {
        versions.add(version);
    }

    @Override
    public void consigner(IdentifiantEtablissement etablissement, EssaiDeFormat essai) {
        essais.add(essai);
    }

    @Override
    public void consigner(IdentifiantEtablissement etablissement, MiseEnVigueurDeFormat miseEnVigueur) {
        misesEnVigueur.add(miseEnVigueur);
    }
}
