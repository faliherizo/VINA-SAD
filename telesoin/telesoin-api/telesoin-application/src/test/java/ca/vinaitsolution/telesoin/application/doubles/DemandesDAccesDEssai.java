package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.usager.AccordDeLaDemandeParFinalite;
import ca.vinaitsolution.telesoin.application.usager.AccorderLAccesDeLaDemande;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortailParFinalite;
import ca.vinaitsolution.telesoin.application.usager.DeposerUneDemandeDAcces;
import ca.vinaitsolution.telesoin.application.usager.GererLesDemandesDAcces;
import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.CourrielDeclare;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.IdentiteDeclaree;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Banc d'essai de la demande d'accès au portail (US-650, ADR-0244), sur le banc du portail de l'usager
 * ({@link PortailDeLUsagerDEssai}) : mêmes registres, même horloge, même messagerie. La file en mémoire, le délai de
 * l'établissement réglable, et les trois cas d'utilisation — dépôt, file du personnel, traitement hors requête.
 * Partagé par les essais unitaires et les scénarios BDD.
 */
public final class DemandesDAccesDEssai {

    public static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);

    public final PortailDeLUsagerDEssai portail = new PortailDeLUsagerDEssai();
    public final DemandesDAccesEnMemoire demandes = new DemandesDAccesEnMemoire();
    public final AtomicReference<DelaiDesDemandesDAcces> delai = new AtomicReference<>(
            DelaiDesDemandesDAcces.parDefaut());
    private final AtomicLong compteur = new AtomicLong();
    /** US-645 : la réémission en libre-service de l'établissement, désactivée par défaut. */
    public final java.util.concurrent.atomic.AtomicBoolean libreService =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    public final DeposerUneDemandeDAcces deposer = new DeposerUneDemandeDAcces(demandes, etablissement -> delai.get(),
            portail.horloge, () -> new UUID(0x650, compteur.incrementAndGet()));
    public final AccorderLAccesDeLaDemande accorder = new AccorderLAccesDeLaDemande(
            new AccorderLAccesDeLaDemande.Sources(demandes, portail.invitations, portail.comptes),
            new AccorderLAccesDeLaDemande.Regles(new AccordDeLaDemandeParFinalite(portail.referentiels.consultation(),
                    portail.declarations, portail.horloge, () -> new UUID(0x651, compteur.incrementAndGet())),
                    new ConsentementAuPortailParFinalite(portail.referentiels.consultation(), portail.declarations),
                    etablissement -> portail.duree.get(), alea(), etablissement -> libreService.get(),
                    portail.horloge, portail.situations), portail.remettre);
    public final GererLesDemandesDAcces gerer = new GererLesDemandesDAcces(demandes, portail.usagers, accorder,
            portail.horloge);
    public final TraiterLesDemandesDAcces traiter = new TraiterLesDemandesDAcces(demandes,
            (etablissement, naissance) -> portail.usagers.contenu.stream()
                    .filter(fiche -> fiche.etablissement().equals(etablissement))
                    .filter(fiche -> fiche.dateDeNaissance().equals(naissance)).toList(),
            gerer, portail.horloge);

    /**
     * Le banc du portail inscrit d'office une Rita Tremblay sans courriel, née le même jour : ici, chaque essai inscrit
     * ses propres fiches, et un homonyme caché fausserait la concordance.
     */
    public DemandesDAccesDEssai() {
        portail.usagers.contenu.removeIf(fiche -> fiche.identifiant().equals(portail.rita));
    }

    /** Une fiche de cet établissement, née le 31 mai 1948, qui porte ce courriel (ou aucun). */
    public IdentifiantUsager inscrire(IdentifiantEtablissement etablissement, String prenom, String nom,
                                      String courriel) {
        Usager fiche = Usager.inscrire(etablissement, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                nom, prenom, NAISSANCE, null, courriel), SourceUsager.SAISIE_MANUELLE,
                PortailDeLUsagerDEssai.DEBUT.minus(Duration.ofDays(30)), "agent.inscription");
        portail.usagers.enregistrer(fiche);
        return fiche.identifiant();
    }

    /** Ce que l'usager saisit au formulaire public. */
    public static DemandeDAccesAuPortail.Saisie saisie(String prenom, String nom, String courriel,
                                                       LangueDeLInvitation langue) {
        return new DemandeDAccesAuPortail.Saisie(new IdentiteDeclaree(prenom, nom, NAISSANCE),
                new CourrielDeclare(courriel), langue);
    }

    /** L'usager dépose sa demande dans la file de cet établissement. */
    public UUID deposer(IdentifiantEtablissement etablissement, DemandeDAccesAuPortail.Saisie saisie) {
        deposer.deposer(ContexteAutorisation.systeme(etablissement), saisie);
        return demandes.contenu.getLast().identifiant();
    }

    public DemandeDAccesAuPortail lue(UUID identifiant) {
        return demandes.contenu.stream().filter(demande -> demande.identifiant().equals(identifiant)).findFirst()
                .orElseThrow();
    }

    private static ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations alea() {
        SecureRandom aleatoire = new SecureRandom();
        return nombre -> {
            byte[] octets = new byte[nombre];
            aleatoire.nextBytes(octets);
            return octets;
        };
    }
}
