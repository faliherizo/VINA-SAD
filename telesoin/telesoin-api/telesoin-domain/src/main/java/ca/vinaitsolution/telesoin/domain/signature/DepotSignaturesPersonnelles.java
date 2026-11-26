package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les signatures personnelles (Liquibase 167, ADR-0126) : celles qui attendent encore, et la preuve de chaque acte
 * qu'une signature personnelle a fondé, en ajout seul. Chaque lecture est bornée à l'établissement, sauf
 * {@link #parEnveloppe}, qui sert la réception des événements du fournisseur avant que l'établissement soit connu.
 */
public interface DepotSignaturesPersonnelles {

    void ouvrir(SignaturePersonnelleEnCours signature);

    /** Remplace l'état d'une signature ouverte. */
    void changer(SignaturePersonnelleEnCours signature);

    Optional<SignaturePersonnelleEnCours> signature(IdentifiantEtablissement etablissement, EnveloppeDeSignature enveloppe);

    /** Toutes établissements confondus : l'enveloppe désigne une seule signature. */
    Optional<SignaturePersonnelleEnCours> parEnveloppe(EnveloppeDeSignature enveloppe);

    /** La dernière signature que cette personne a ouverte sur ce document, s'il y en a une. */
    Optional<SignaturePersonnelleEnCours> derniere(IdentifiantEtablissement etablissement,
                                                   DocumentSignable.Reference reference, String intervenant);

    /** Conserve la preuve du dernier acte du dossier. */
    void conserver(DossierDeSignature dossier, PreuveDeSignaturePersonnelle preuve);

    /** Les preuves des actes d'un dossier, par identifiant d'acte. */
    Map<UUID, PreuveDeSignaturePersonnelle> preuves(IdentifiantEtablissement etablissement, UUID dossier);
}
