package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.application.signature.ChoixDeLaSignatureSurPlace;
import ca.vinaitsolution.telesoin.application.signature.SignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.AucuneSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.DemandeDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.OffreDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.SessionDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.QualiteSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignataireSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignatureNonOfferte;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * La signature de l'usager sur place (critère 7.6, ADR-0209), traduite pour le suivi des services rendus vers le port
 * de signature personnelle de l'ADR-0126 : un signataire « sur place » dont le fournisseur atteste l'intervenant
 * présent, sur une enveloppe « empreinte ». Le suivi des services rendus n'en connaît que l'empreinte, l'enveloppe et
 * le sceau.
 *
 * <p>Le fournisseur se retient par établissement en paramètre (US-636, ADR-0242), ou dans la configuration de
 * l'environnement ({@code telesoin.signature-electronique.sur-place.par-etablissement.<code>}), le niveau exigé de
 * l'attestation aussi ({@code …sur-place.niveau}, simple par défaut : c'est l'intervenant présent qu'on atteste, pas l'usager). Un refus du
 * fournisseur devient un refus de la confirmation, qui dit quoi faire.
 */
public final class SignaturesSurPlaceParLeFournisseur implements SignaturesSurPlace {

    private final SignaturesPersonnelles fournisseurs;
    private final ChoixDeLaSignatureSurPlace choix;
    private final Map<String, String> origines;
    private final NiveauDeSignature niveau;

    /**
     * @param parEtablissement le fournisseur retenu, par code d'établissement
     * @param origines         l'origine de l'interface intégrée, par fournisseur
     */
    public SignaturesSurPlaceParLeFournisseur(SignaturesPersonnelles fournisseurs, Map<String, String> parEtablissement,
                                              Map<String, String> origines, NiveauDeSignature niveau) {
        this(fournisseurs, parConfiguration(parEtablissement, origines), origines, niveau);
    }

    /**
     * @param choix    le fournisseur retenu pour l'établissement, par paramètre ou par configuration (US-636)
     * @param origines l'origine de l'interface intégrée, par fournisseur
     */
    public SignaturesSurPlaceParLeFournisseur(SignaturesPersonnelles fournisseurs, ChoixDeLaSignatureSurPlace choix,
                                              Map<String, String> origines, NiveauDeSignature niveau) {
        this.fournisseurs = fournisseurs;
        this.choix = choix;
        this.origines = Map.copyOf(origines);
        this.niveau = niveau;
    }

    /**
     * Le fournisseur retenu par la configuration de l'environnement, par code d'établissement : un fournisseur retenu
     * mais non configuré fait refuser le démarrage.
     */
    public static ChoixDeLaSignatureSurPlace parConfiguration(Map<String, String> parEtablissement,
                                                              Map<String, String> origines) {
        parEtablissement.values().stream().filter(fournisseur -> !origines.containsKey(fournisseur)).findFirst()
                .ifPresent(fournisseur -> {
                    throw new IllegalStateException("Signature sur place « %s » retenue, mais ce fournisseur n'est pas "
                            .formatted(fournisseur) + "configuré (ADR-0209).");
                });
        Map<String, String> retenus = Map.copyOf(parEtablissement);
        return etablissement -> Optional.ofNullable(retenus.get(etablissement.code()));
    }

    /** Un fournisseur retenu sans origine configurée n'est pas offert : le refus dit quoi corriger, sans autre voie. */
    @Override
    public Optional<OffreDeSignatureSurPlace> offre(IdentifiantEtablissement etablissement) {
        return choix.fournisseurDe(etablissement).map(fournisseur -> new OffreDeSignatureSurPlace(fournisseur,
                Optional.ofNullable(origines.get(fournisseur)).orElseThrow(() -> new VoieDeSignatureNonOfferte(
                        UsageDeSignature.SUR_PLACE, new VoieDeSignature(fournisseur)))));
    }

    @Override
    public SessionDeSignatureSurPlace ouvrir(DemandeDeSignatureSurPlace demande) {
        OffreDeSignatureSurPlace offre = exigerLOffre(demande.etablissement());
        DemandeDeSignatureSurPlace.Accompagnant present = demande.accompagnant();
        SignataireSurPlace signataire = new SignataireSurPlace(demande.signataire().nom(),
                qualite(demande.signataire().qualite()), demande.signataire().represente(),
                new SignataireAtteste(present.compte(), present.compte(),
                        new PreuveDAuthentification(present.authentifieLe(), present.methodes())));
        SessionDeSignaturePersonnelle session = refusParLeFournisseur(() -> service(offre).ouvrir(
                new DemandeDeSignaturePersonnelle(new EmpreinteDuContenu(demande.empreinte()), demande.reference(),
                        signataire, niveau, demande.langue())));
        return new SessionDeSignatureSurPlace(session.enveloppe().identifiant(), session.adresse().toString(),
                offre.origine(), session.expireLe());
    }

    @Override
    public SceauDeLaPreuve sceauDeLaSignature(IdentifiantEtablissement etablissement, String enveloppe,
                                              String empreinte) {
        IssueDeSignaturePersonnelle issue = issue(etablissement, enveloppe, empreinte);
        SceauElectronique sceau = issue.signature().map(IssueDeSignaturePersonnelle.SignatureRecueillie::sceau)
                .filter(scelle -> scelle.empreinte().hex().equals(empreinte))
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.signature.sur-place-pas-signee",
                        "Le fournisseur ne dit pas cette signature faite : elle est encore en cours, refusée, expirée "
                                + "ou annulée. Faites signer de nouveau."));
        return new SceauDeLaPreuve(sceau.fournisseur(), sceau.empreinte().hex(), sceau.signature(), sceau.horodate(),
                sceau.scelleLe());
    }

    @Override
    public void annuler(IdentifiantEtablissement etablissement, String enveloppe, String empreinte) {
        IssueDeSignaturePersonnelle issue = issue(etablissement, enveloppe, empreinte);
        if (issue.statut() == IssueDeSignaturePersonnelle.Statut.SIGNEE) {
            throw new RegleMetierViolee("refus.infrastructure.signature.sur-place-deja-signee",
                    "Cette signature est déjà faite chez le fournisseur : confirmez le service.");
        }
        refusParLeFournisseur(() -> {
            service(exigerLOffre(etablissement)).annuler(new EnveloppeDeSignature(enveloppe));
            return issue;
        });
    }

    /** L'état de l'enveloppe chez le fournisseur, qui doit porter cette empreinte. */
    private IssueDeSignaturePersonnelle issue(IdentifiantEtablissement etablissement, String enveloppe,
                                              String empreinte) {
        ServiceDeSignaturePersonnelle service = service(exigerLOffre(etablissement));
        return refusParLeFournisseur(() -> service.issue(new EnveloppeDeSignature(enveloppe),
                new EmpreinteDuContenu(empreinte)));
    }

    private OffreDeSignatureSurPlace exigerLOffre(IdentifiantEtablissement etablissement) {
        return offre(etablissement).orElseThrow(AucuneSignatureSurPlace::nonOfferte);
    }

    private ServiceDeSignaturePersonnelle service(OffreDeSignatureSurPlace offre) {
        return fournisseurs.de(offre.fournisseur());
    }

    /** La qualité du suivi des services rendus, en code du référentiel du fournisseur. */
    static QualiteSurPlace qualite(QualiteDuSignataire qualite) {
        return qualite == QualiteDuSignataire.REPRESENTANT ? QualiteSurPlace.REPRESENTANT_LEGAL
                : QualiteSurPlace.USAGER;
    }

    /**
     * Le fournisseur refuse (attestation, enveloppe inconnue ou d'une autre empreinte, état) : un refus qui dit quoi
     * faire, plutôt qu'un conflit propre au module des signatures.
     */
    private static <T> T refusParLeFournisseur(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (ActeDeSignatureEnConflit refus) {
            throw new RegleMetierViolee("refus.infrastructure.signature.sur-place-refusee-par-le-fournisseur",
                    "Le fournisseur de signature refuse cette signature sur place, ou ne la relie pas à cette "
                            + "confirmation : rouvrez la signature avec les mêmes renseignements.");
        }
    }
}
