package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.AucuneSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.DemandeDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.OffreDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.SessionDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Un fournisseur de signature sur place d'essai (ADR-0209), qui tient ses enveloppes comme VinaSign : chacune porte
 * l'empreinte demandée, se signe (comme l'usager dans l'iframe), et ne se relit que pour cette empreinte. Éteint tant
 * que l'essai ne l'offre pas.
 */
public final class SignaturesSurPlaceDEssai implements SignaturesSurPlace {

    public static final String FOURNISSEUR = "vinasign";
    public static final String ORIGINE = "https://signer.vinasign.essai";

    private final Instant maintenant;
    private final Map<String, String> empreintes = new HashMap<>();
    private final Set<String> signees = new HashSet<>();
    private final Set<String> annulees = new HashSet<>();
    private final List<DemandeDeSignatureSurPlace> demandes = new ArrayList<>();
    private boolean offerte;

    public SignaturesSurPlaceDEssai(Instant maintenant) {
        this.maintenant = maintenant;
    }

    /** L'établissement retient ce fournisseur. */
    public void offrir() {
        offerte = true;
    }

    /** L'usager signe dans l'iframe. */
    public void signer(String enveloppe) {
        signees.add(enveloppe);
    }

    public List<DemandeDeSignatureSurPlace> demandes() {
        return List.copyOf(demandes);
    }

    public boolean estAnnulee(String enveloppe) {
        return annulees.contains(enveloppe);
    }

    @Override
    public Optional<OffreDeSignatureSurPlace> offre(IdentifiantEtablissement etablissement) {
        return offerte ? Optional.of(new OffreDeSignatureSurPlace(FOURNISSEUR, ORIGINE)) : Optional.empty();
    }

    @Override
    public SessionDeSignatureSurPlace ouvrir(DemandeDeSignatureSurPlace demande) {
        if (!offerte) {
            throw AucuneSignatureSurPlace.nonOfferte();
        }
        demandes.add(demande);
        String enveloppe = "enveloppe-" + demandes.size();
        empreintes.put(enveloppe, demande.empreinte());
        return new SessionDeSignatureSurPlace(enveloppe, ORIGINE + "/integre/jeton-" + demandes.size(), ORIGINE,
                maintenant.plusSeconds(300));
    }

    @Override
    public SceauDeLaPreuve sceauDeLaSignature(IdentifiantEtablissement etablissement, String enveloppe,
                                              String empreinte) {
        exigerLEmpreinte(enveloppe, empreinte);
        if (!signees.contains(enveloppe)) {
            throw new RegleMetierViolee("Le fournisseur d'essai ne dit pas cette signature faite.");
        }
        return new SceauDeLaPreuve(FOURNISSEUR, empreinte, Optional.of("Q01TIGTDqXRhZ2U="), true, maintenant);
    }

    @Override
    public void annuler(IdentifiantEtablissement etablissement, String enveloppe, String empreinte) {
        exigerLEmpreinte(enveloppe, empreinte);
        if (signees.contains(enveloppe)) {
            throw new RegleMetierViolee("Déjà signée chez le fournisseur d'essai.");
        }
        annulees.add(enveloppe);
    }

    private void exigerLEmpreinte(String enveloppe, String empreinte) {
        if (!empreinte.equals(empreintes.get(enveloppe))) {
            throw new RegleMetierViolee("Le fournisseur d'essai ne relie pas cette enveloppe à cette empreinte.");
        }
    }
}
