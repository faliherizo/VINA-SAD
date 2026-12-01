package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDOuverture;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeComplement;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeCompteRendu;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeMesure;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDePreuve;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeRapport;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeSignalement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.securite.Complement;
import ca.vinaitsolution.telesoin.domain.securite.CompteRenduDeMesure;
import ca.vinaitsolution.telesoin.domain.securite.DepotEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.EcheanceDeMesure;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.InscriptionAuRegistre;
import ca.vinaitsolution.telesoin.domain.securite.MesureDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Ouverture;
import ca.vinaitsolution.telesoin.domain.securite.Preuve;
import ca.vinaitsolution.telesoin.domain.securite.RapportPostEvenement;
import ca.vinaitsolution.telesoin.domain.securite.Signalement;
import ca.vinaitsolution.telesoin.domain.securite.Signature;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * FONC-S08 (Contrat 10.23.05) — l'exploitation tient le registre des événements de sécurité de chaque
 * établissement : ouverture, signalement, mesures et comptes rendus, preuves, compléments, rapport.
 *
 * <p>L'exploitation, non l'établissement : c'est le fournisseur qui s'engage à détecter, signaler et
 * enquêter; l'organisme reçoit le signalement, le consulte et y ajoute ses observations. Chaque acte
 * réussi est aussi versé au journal de l'établissement concerné (DYN-SA-09), qui voit ainsi quand son
 * événement a été ouvert et signalé.
 */
public class TenirLeRegistreDeSecurite {

    private final DepotEtablissements etablissements;
    private final DepotEvenementsDeSecurite depot;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public TenirLeRegistreDeSecurite(DepotEtablissements etablissements, DepotEvenementsDeSecurite depot,
                                     Clock horloge, Supplier<UUID> identifiants) {
        this.etablissements = etablissements;
        this.depot = depot;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite ouvrir(ContexteAutorisation contexte, @EtablissementVise String code,
                                         DemandeDOuverture demande) {
        IdentifiantEtablissement etablissement = exigerExploitation(contexte, code);
        Signature signature = signer(contexte);
        EvenementDeSecurite evenement = EvenementDeSecurite.ouvrir(identifiants.get(), etablissement,
                new Ouverture(demande.titre(), demande.priseDeConnaissance() == null
                        ? signature.a() : demande.priseDeConnaissance(), null, signature));
        depot.ouvrir(evenement);
        return VueEvenementDeSecurite.de(evenement, signature.a());
    }

    /** Le signalement initial et les mesures connues à ce moment, signés du même instant. */
    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite signaler(ContexteAutorisation contexte, @EtablissementVise String code,
                                           UUID evenement, DemandeDeSignalement demande) {
        EvenementDeSecurite courant = evenement(contexte, code, evenement);
        Signature signature = signer(contexte);
        Signalement signalement = new Signalement(demande.rubriques(), signature);
        EvenementDeSecurite signale = courant.signaler(signalement);
        List<MesureDeSecurite> mesures = demande.mesuresInitiales().stream()
                .map(mesure -> mesure(mesure, signature)).toList();
        for (MesureDeSecurite mesure : mesures) {
            signale = signale.inscrire(mesure);
        }
        depot.signaler(evenement, signalement);
        mesures.forEach(mesure -> depot.inscrire(evenement, mesure));
        return VueEvenementDeSecurite.de(signale, signature.a());
    }

    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite consignerUneMesure(ContexteAutorisation contexte, @EtablissementVise String code,
                                                     UUID evenement, DemandeDeMesure demande) {
        return ajouter(evenement(contexte, code, evenement), contexte, signature -> mesure(demande, signature));
    }

    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite rendreCompte(ContexteAutorisation contexte, @EtablissementVise String code,
                                               UUID evenement, DemandeDeCompteRendu demande) {
        return ajouter(evenement(contexte, code, evenement), contexte, signature ->
                new CompteRenduDeMesure(identifiants.get(), demande.mesure(), demande.texte(), signature));
    }

    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite consignerUnePreuve(ContexteAutorisation contexte, @EtablissementVise String code,
                                                     UUID evenement, DemandeDePreuve demande) {
        return ajouter(evenement(contexte, code, evenement), contexte, signature ->
                new Preuve(identifiants.get(), demande.description(), demande.conservation(), signature));
    }

    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite completer(ContexteAutorisation contexte, @EtablissementVise String code,
                                            UUID evenement, DemandeDeComplement demande) {
        return ajouter(evenement(contexte, code, evenement), contexte, signature ->
                new Complement(identifiants.get(), demande.rubrique(), demande.texte(), signature));
    }

    @Journalise(ActeJournalise.TENIR_LE_REGISTRE_DE_SECURITE)
    public VueEvenementDeSecurite rapporter(ContexteAutorisation contexte, @EtablissementVise String code,
                                            UUID evenement, DemandeDeRapport demande) {
        EvenementDeSecurite courant = evenement(contexte, code, evenement);
        RapportPostEvenement rapport = new RapportPostEvenement(demande.causes(), demande.actions(),
                demande.mesuresDePrevention(), signer(contexte));
        EvenementDeSecurite rapporte = courant.rapporter(rapport);
        depot.rapporter(evenement, rapport);
        return VueEvenementDeSecurite.de(rapporte, rapport.signature().a());
    }

    private VueEvenementDeSecurite ajouter(EvenementDeSecurite courant, ContexteAutorisation contexte,
                                           Function<Signature, InscriptionAuRegistre> inscription) {
        InscriptionAuRegistre ajoutee = inscription.apply(signer(contexte));
        EvenementDeSecurite suivant = courant.inscrire(ajoutee);
        depot.inscrire(courant.identifiant(), ajoutee);
        return VueEvenementDeSecurite.de(suivant, ajoutee.signature().a());
    }

    private MesureDeSecurite mesure(DemandeDeMesure demande, Signature signature) {
        return new MesureDeSecurite(identifiants.get(), demande.description(),
                new EcheanceDeMesure(demande.etat(), demande.date()), signature);
    }

    private Signature signer(ContexteAutorisation contexte) {
        return new Signature(contexte.identifiantUtilisateur(), horloge.instant());
    }

    private EvenementDeSecurite evenement(ContexteAutorisation contexte, String code, UUID evenement) {
        return depot.de(exigerExploitation(contexte, code), evenement).orElseThrow(() -> new RessourceIntrouvable("refus.application.securite.aucun-evenement-securite-etablissement",
                "Aucun événement de sécurité « {{evenement}} » pour l'établissement « {{code}} ».",
                ParametreDeRefus.texte("evenement", String.valueOf(evenement)),
                ParametreDeRefus.texte("code", String.valueOf(code))));
    }

    private IdentifiantEtablissement exigerExploitation(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.securite.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }
}
