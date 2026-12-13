package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.EtatDuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.HistoriqueDuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.PolitiqueDesFinalites;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.FinalitePortailAbsente;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * L'accord de la demande d'accès consigné à chaque finalité active qui gouverne le portail et n'est pas déjà accordée
 * (US-650, critère 16.18, ADR-0028) : moyen {@value #MOYEN}, texte {@value #TEXTE_DE_LA_DEMANDE}, recueilli par qui
 * accepte la demande — une intervenante, ou « systeme » quand la concordance est automatique.
 */
public class AccordDeLaDemandeParFinalite implements AccordDeLaDemande {

    /** Code du moyen de recueil « par la demande d'accès de l'usager » (Liquibase 378 / 379). */
    public static final String MOYEN = "DEMANDE_D_ACCES_AU_PORTAIL";

    /** Le texte que l'écran public présente à côté de la case d'accord (clé de libellé, version). */
    static final String TEXTE_DE_LA_DEMANDE = "ecran.connexion.demande-d-acces.accord v1";

    private final ConsulterLesReferentiels referentiels;
    private final DepotDeclarationsDeConsentement declarations;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public AccordDeLaDemandeParFinalite(ConsulterLesReferentiels referentiels,
                                        DepotDeclarationsDeConsentement declarations, Clock horloge,
                                        Supplier<UUID> identifiants) {
        this.referentiels = referentiels;
        this.declarations = declarations;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    @Override
    public void consigner(ContexteAutorisation contexte, IdentifiantUsager usager) {
        List<FinaliteDeConsentement> duPortail = finalitesDuPortail(contexte);
        IdentifiantValeur moyen = moyen(contexte);
        List<DeclarationDeConsentement> deLUsager = declarations.deLUsager(contexte.etablissement(), usager);
        duPortail.stream()
                .filter(finalite -> PolitiqueDesFinalites.etat(finalite.id(), deLUsager) != EtatDuConsentement.ACCORDE)
                .forEach(finalite -> declarations.ajouter(accord(contexte, usager, finalite, deLUsager, moyen)));
    }

    private List<FinaliteDeConsentement> finalitesDuPortail(ContexteAutorisation contexte) {
        List<FinaliteDeConsentement> duPortail = referentiels.referentiel(contexte.etablissement(),
                        FinaliteDeConsentement.REFERENTIEL).valeurs().stream().map(FinaliteDeConsentement::depuis)
                .filter(finalite -> finalite.gouverne(TraitementSoumisAuConsentement.PORTAIL)).toList();
        if (duPortail.isEmpty()) {
            throw new FinalitePortailAbsente();
        }
        return duPortail;
    }

    private IdentifiantValeur moyen(ContexteAutorisation contexte) {
        return referentiels.referentiel(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL_DU_MOYEN)
                .valeurs().stream().filter(valeur -> MOYEN.equals(valeur.code()) && valeur.active()).findFirst()
                .orElseThrow(MoyenDeLaDemandeAbsent::new).id();
    }

    private DeclarationDeConsentement accord(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             FinaliteDeConsentement finalite,
                                             List<DeclarationDeConsentement> deLUsager, IdentifiantValeur moyen) {
        List<DeclarationDeConsentement> precedentes = deLUsager.stream()
                .filter(declaration -> declaration.finalite().equals(finalite.id())).toList();
        return new HistoriqueDuConsentement(contexte.etablissement(), usager, finalite.id(), precedentes).declarer(
                identifiants.get(), DeclarationDeConsentement.Nature.ACCORD, new DeclarationDeConsentement.Preuve(
                        horloge.instant(), contexte.identifiantUtilisateur(), moyen, TEXTE_DE_LA_DEMANDE, null));
    }
}
