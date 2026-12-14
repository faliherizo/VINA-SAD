package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.OrigineDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des invitations au portail (US-642, ADR-0244), cloisonné par établissement. */
@Repository
public class DepotInvitationsAuPortailDeLUsagerJpa implements DepotInvitationsAuPortailDeLUsager {

    private final Repositories.InvitationAuPortailDeLUsagerRepository repository;

    public DepotInvitationsAuPortailDeLUsagerJpa(Repositories.InvitationAuPortailDeLUsagerRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(InvitationAuPortailDeLUsager invitation) {
        repository.save(versLigne(invitation));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InvitationAuPortailDeLUsager> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return repository.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotInvitationsAuPortailDeLUsagerJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitationAuPortailDeLUsager> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return repository.findByEtablissementAndUsagerIdOrderByEmiseADescIdentifiantDesc(
                contexte.etablissement().code(), usager.valeur()).stream()
                .map(DepotInvitationsAuPortailDeLUsagerJpa::versDomaine).toList();
    }

    /**
     * Hors cloisonnement : appelée sous le contournement de l'authentification, le jeton désignant l'établissement.
     *
     * <p>Verrou pessimiste plutôt qu'une mise à jour conditionnelle ({@code … where etat actif}) : l'activation
     * décide de bien plus que la consommation — preuve, essai faux compté, révocation au cinquième, ouverture du
     * compte —, et ces règles vivent dans l'agrégat. Une mise à jour conditionnelle protégerait la seule consommation
     * et obligerait à redire en SQL le compteur et la révocation; le verrou sérialise toute la décision d'une même
     * invitation et laisse l'agrégat seul juge. Il est portable par JPA ({@code PESSIMISTIC_WRITE} :
     * {@code select … for update} sur PostgreSQL, {@code with (updlock, holdlock, rowlock)} sur SQL Server) et ne
     * retient qu'une ligne, le temps d'une activation. Propagation par défaut : dans l'unité de l'activation, le
     * verrou dure jusqu'à sa validation ou son annulation.
     */
    @Override
    @Transactional
    public Optional<InvitationAuPortailDeLUsager> verrouilleePourLActivation(EmpreinteDeSecret jeton) {
        return repository.verrouillerParEmpreinteDuJeton(jeton.hexadecimal())
                .map(DepotInvitationsAuPortailDeLUsagerJpa::versDomaine);
    }

    /** Hors cloisonnement : appelée à la connexion, avant que l'établissement du compte soit posé. */
    @Override
    @Transactional(readOnly = true)
    public Optional<InvitationAuPortailDeLUsager> ayantOuvertLeCompte(String identifiantDeConnexion) {
        return repository.findFirstByCompteOuvertOrderByConsommeeADesc(identifiantDeConnexion)
                .map(DepotInvitationsAuPortailDeLUsagerJpa::versDomaine);
    }

    private static InvitationAuPortailDeLUsagerJpa versLigne(InvitationAuPortailDeLUsager invitation) {
        InvitationAuPortailDeLUsagerJpa ligne = new InvitationAuPortailDeLUsagerJpa();
        ligne.setIdentifiant(invitation.identifiant());
        ligne.setEtablissement(invitation.etablissement().code());
        ligne.setUsagerId(invitation.usager().valeur());
        ligne.setNature(invitation.nature().name());
        invitation.proche().ifPresent(proche -> versLigne(proche, ligne));
        ligne.setEmpreinteDuJeton(invitation.secrets().jeton().hexadecimal());
        ligne.setEmpreinteDuCode(invitation.secrets().code().hexadecimal());
        InvitationAuPortailDeLUsager.Cycle cycle = invitation.cycle();
        ligne.setEmiseA(cycle.emiseA());
        ligne.setEcheance(cycle.echeance());
        ligne.setEmisePar(cycle.emisePar());
        ligne.setRevoqueeA(cycle.revoqueeA());
        ligne.setRevoqueePar(cycle.revoqueePar());
        ligne.setConsommeeA(cycle.consommeeA());
        InvitationAuPortailDeLUsager.Activation activation = invitation.activation();
        ligne.setOrigine(activation.origine().name());
        ligne.setEchecsDActivation(activation.echecs());
        ligne.setCompteOuvert(activation.compteOuvert());
        ligne.setSecondFacteurImpose(activation.secondFacteurImpose());
        return ligne;
    }

    private static void versLigne(ProcheInvite proche, InvitationAuPortailDeLUsagerJpa ligne) {
        ligne.setNomDuProche(proche.nom());
        ligne.setConsultation(proche.portee().consultationMesures());
        ligne.setSaisie(proche.portee().saisieMesures());
        ligne.setNotifications(proche.portee().receptionNotifications());
        ligne.setRepresentation(proche.portee().representation());
        ligne.setTypeBeneficiaireId(proche.type().valeur());
    }

    private static InvitationAuPortailDeLUsager versDomaine(InvitationAuPortailDeLUsagerJpa ligne) {
        Optional<ProcheInvite> proche = NatureDInvitation.valueOf(ligne.getNature()) == NatureDInvitation.PROCHE
                ? Optional.of(new ProcheInvite(ligne.getNomDuProche(), new PorteeConsentement(ligne.getConsultation(),
                        ligne.getSaisie(), ligne.getNotifications(), Boolean.TRUE.equals(ligne.getRepresentation())),
                        new IdentifiantValeur(ligne.getTypeBeneficiaireId())))
                : Optional.empty();
        return InvitationAuPortailDeLUsager.reconstituer(ligne.getIdentifiant(),
                new InvitationAuPortailDeLUsager.Destination(new IdentifiantUsager(ligne.getUsagerId()),
                        new IdentifiantEtablissement(ligne.getEtablissement()), proche),
                new InvitationAuPortailDeLUsager.Secrets(new EmpreinteDeSecret(ligne.getEmpreinteDuJeton()),
                        new EmpreinteDeSecret(ligne.getEmpreinteDuCode())),
                new InvitationAuPortailDeLUsager.Cycle(ligne.getEmiseA(), ligne.getEcheance(), ligne.getEmisePar(),
                        ligne.getRevoqueeA(), ligne.getRevoqueePar(), ligne.getConsommeeA()),
                new InvitationAuPortailDeLUsager.Activation(OrigineDeLInvitation.valueOf(ligne.getOrigine()),
                        ligne.getEchecsDActivation(), ligne.getCompteOuvert(), ligne.isSecondFacteurImpose()));
    }
}
