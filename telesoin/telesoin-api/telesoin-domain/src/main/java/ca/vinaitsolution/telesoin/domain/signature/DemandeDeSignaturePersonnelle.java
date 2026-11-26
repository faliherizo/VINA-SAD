package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Ce que Télésoin confie au fournisseur pour ouvrir une signature personnelle, en mode « empreinte » (ADR-0126) :
 * l'empreinte du contenu canonique, une référence non nominative, le signataire, le niveau exigé et la langue de
 * l'interface. Ni le document, ni l'usager, ni le titre : aucun renseignement de santé ne quitte Télésoin.
 *
 * @param reference identifiant opaque, propre à la demande (l'acte à venir)
 * @param langue    code de langue de l'interface du signataire (fr, en)
 */
public record DemandeDeSignaturePersonnelle(EmpreinteDuContenu empreinte, String reference, SignatairePersonnel signataire,
                                            NiveauDeSignature niveau, String langue) {

    private static final Pattern REFERENCE = Pattern.compile("[A-Za-z0-9-]{8,64}");
    private static final Pattern LANGUE = Pattern.compile("[a-z]{2}");

    public DemandeDeSignaturePersonnelle {
        Objects.requireNonNull(empreinte, "empreinte");
        Objects.requireNonNull(signataire, "signataire");
        Objects.requireNonNull(niveau, "niveau");
        if (reference == null || !REFERENCE.matcher(reference).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.reference-opaque",
                    "La référence d'une signature personnelle est un identifiant opaque.");
        }
        if (langue == null || !LANGUE.matcher(langue).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.langue-du-signataire",
                    "Langue de l'interface du signataire invalide.");
        }
    }
}
