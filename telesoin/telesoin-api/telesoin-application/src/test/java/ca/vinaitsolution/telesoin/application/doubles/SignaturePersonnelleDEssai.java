package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import java.net.URI;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Un fournisseur de signature personnelle en mémoire (ADR-0126), fidèle au contrat du port éprouvé contre le vrai
 * VinaSign : il retient chaque demande, laisse l'essai jouer le signataire (signer, refuser) et scelle l'empreinte par
 * le fournisseur tiers d'essai. Il peut être rendu indisponible, ou sceller une autre empreinte que celle demandée.
 */
public final class SignaturePersonnelleDEssai implements ServiceDeSignaturePersonnelle {

    public static final String FOURNISSEUR = "tiers-essai";
    public static final String ORIGINE = "https://signer.vinasign.essai";

    private record Ouverte(DemandeDeSignaturePersonnelle demande, Statut statut) {
    }

    private final Clock horloge;
    private final SignatureElectroniqueDEssai cachet;
    private final Map<String, Ouverte> enveloppes = new LinkedHashMap<>();
    private boolean indisponible;
    private EmpreinteDuContenu falsifiee;

    public SignaturePersonnelleDEssai(Clock horloge, SignatureElectroniqueDEssai cachet) {
        this.horloge = horloge;
        this.cachet = cachet;
    }

    public void rendreIndisponible() {
        indisponible = true;
    }

    /** Le fournisseur scellera cette empreinte au lieu de celle demandée. */
    public void falsifier(EmpreinteDuContenu autre) {
        falsifiee = autre;
    }

    /** La dernière demande reçue : ce que Télésoin a confié au fournisseur. */
    public DemandeDeSignaturePersonnelle derniereDemande() {
        return enveloppes.values().stream().reduce((premiere, seconde) -> seconde).orElseThrow().demande();
    }

    public void signer(EnveloppeDeSignature enveloppe) {
        changer(enveloppe, Statut.SIGNEE);
    }

    public void changer(EnveloppeDeSignature enveloppe, Statut statut) {
        enveloppes.computeIfPresent(enveloppe.identifiant(), (cle, ouverte) -> new Ouverte(ouverte.demande(), statut));
    }

    @Override
    public String fournisseur() {
        return FOURNISSEUR;
    }

    @Override
    public SessionDeSignaturePersonnelle ouvrir(DemandeDeSignaturePersonnelle demande) {
        exigerDisponible();
        String id = UUID.randomUUID().toString();
        enveloppes.put(id, new Ouverte(demande, Statut.EN_COURS));
        return new SessionDeSignaturePersonnelle(new EnveloppeDeSignature(id), URI.create(ORIGINE + "/integre/" + id),
                horloge.instant().plusSeconds(300));
    }

    @Override
    public IssueDeSignaturePersonnelle issue(EnveloppeDeSignature enveloppe, EmpreinteDuContenu empreinte) {
        exigerDisponible();
        Ouverte ouverte = enveloppes.get(enveloppe.identifiant());
        if (ouverte == null || !ouverte.demande().empreinte().equals(empreinte)) {
            throw new ActeDeSignatureEnConflit("Enveloppe inconnue pour cette empreinte.");
        }
        if (ouverte.statut() != Statut.SIGNEE) {
            return IssueDeSignaturePersonnelle.sans(ouverte.statut());
        }
        return IssueDeSignaturePersonnelle.signee(new IssueDeSignaturePersonnelle.SignatureRecueillie(
                "signataire-" + enveloppe.identifiant(), horloge.instant(),
                cachet.sceller(falsifiee == null ? empreinte : falsifiee)));
    }

    @Override
    public void annuler(EnveloppeDeSignature enveloppe) {
        exigerDisponible();
        changer(enveloppe, Statut.ANNULEE);
    }

    private void exigerDisponible() {
        if (indisponible) {
            throw new SignatureElectroniqueIndisponible("Le fournisseur de signature personnelle d'essai ne répond pas.");
        }
    }
}
