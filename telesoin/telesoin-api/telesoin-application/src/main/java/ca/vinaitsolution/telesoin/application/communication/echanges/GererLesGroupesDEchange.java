package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges.Lecteur;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueFilOuvert;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges.CompteDePartenaireAdmissible;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Composer les échanges (addenda 1, Q35; ADR-0182) : créer un groupe transverse — un responsable —, y inviter des
 * collègues et, explicitement, le compte d'un partenaire actif; nommer les modérateurs, retirer, quitter, archiver;
 * ouvrir le fil à deux avec un collègue — le même, s'il existe déjà.
 *
 * <p>Un partenaire n'entre que par l'invitation d'un modérateur, dans ce groupe-là : jamais dans un groupe d'équipe,
 * jamais dans un fil à deux. Son rattachement est vérifié à l'invitation, puis à chacune de ses lectures.
 */
public class GererLesGroupesDEchange {

    private final SourcesDesEchanges sources;
    private final AccesAuxEchanges acces;

    public GererLesGroupesDEchange(SourcesDesEchanges sources) {
        this.sources = sources;
        this.acces = new AccesAuxEchanges(sources);
    }

    /** Ce qu'on demande en créant un groupe : son nom, et les collègues à y faire entrer d'emblée. */
    public record NouveauGroupe(String nom, List<String> membres) {
    }

    /** Une personne à faire entrer, et son rôle : un compte de partenaire entre comme membre, jamais modérateur. */
    public record Invitation(String compte, String role) {
    }

    @Journalise(ActeJournalise.GERER_UN_GROUPE_D_ECHANGE)
    public VueFilOuvert creer(ContexteAutorisation contexte, NouveauGroupe demande) {
        Lecteur lecteur = acces.exigerUnePersonneDeLEtablissement(contexte);
        AccesAuxEchanges.exigerDAnimer(contexte);
        Instant maintenant = maintenant();
        Set<String> membres = new LinkedHashSet<>();
        (demande.membres() == null ? List.<String>of() : demande.membres())
                .forEach(compte -> membres.add(acces.exigerUnCollegue(contexte, compte)));
        membres.remove(lecteur.compte());
        Fil fil = Fil.transverse(new Fil.Creation(contexte.etablissement(), lecteur.compte(), maintenant,
                sources.temps().identifiants()), demande.nom());
        membres.forEach(compte -> fil.inviter(new Fil.Invitation(compte, RoleDansLeFil.MEMBRE, Optional.empty(),
                lecteur.compte()), sources.temps().identifiants().get(), maintenant));
        sources.depots().echanges().creer(fil);
        return new VueFilOuvert(fil.identifiant().toString(), true);
    }

    @Journalise(ActeJournalise.GERER_UN_GROUPE_D_ECHANGE)
    public VueFilOuvert inviter(ContexteAutorisation contexte, String filVise, Invitation invitation) {
        Lecteur lecteur = acces.exigerUnePersonneDeLEtablissement(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        RoleDansLeFil role = role(invitation.role());
        String compte = invitation.compte() == null ? "" : invitation.compte().strip();
        Optional<CompteDePartenaireAdmissible> partenaire = sources.annuaire().partenaires()
                .duCompte(contexte, compte);
        String invite = partenaire.isPresent() ? compte : acces.exigerUnCollegue(contexte, compte);
        Participation participation = fil.inviter(new Fil.Invitation(invite, role,
                partenaire.map(CompteDePartenaireAdmissible::partenaire), lecteur.compte()),
                sources.temps().identifiants().get(), maintenant());
        sources.depots().echanges().ajouter(fil.identifiant(), fil.etablissement(), participation);
        return new VueFilOuvert(fil.identifiant().toString(), false);
    }

    @Journalise(ActeJournalise.GERER_UN_GROUPE_D_ECHANGE)
    public VueFilOuvert changerLeRole(ContexteAutorisation contexte, String filVise, Invitation invitation) {
        Lecteur lecteur = acces.exigerUnePersonneDeLEtablissement(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Fil.Remplacement remplacement = fil.changerLeRole(new Fil.Invitation(invitation.compte(),
                role(invitation.role()), Optional.empty(), lecteur.compte()), sources.temps().identifiants().get(),
                maintenant());
        DepotEchanges depot = sources.depots().echanges();
        depot.clore(fil.identifiant(), fil.etablissement(), remplacement.close());
        depot.ajouter(fil.identifiant(), fil.etablissement(), remplacement.nouvelle());
        return new VueFilOuvert(fil.identifiant().toString(), false);
    }

    /** Quitter soi-même un groupe transverse, ou — modérateur — en retirer une autre personne, partenaire compris. */
    @Journalise(ActeJournalise.GERER_UN_GROUPE_D_ECHANGE)
    public VueFilOuvert retirer(ContexteAutorisation contexte, String filVise, String compte) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Participation close = fil.retirer(compte, lecteur.compte(), maintenant());
        sources.depots().echanges().clore(fil.identifiant(), fil.etablissement(), close);
        return new VueFilOuvert(fil.identifiant().toString(), false);
    }

    @Journalise(ActeJournalise.GERER_UN_GROUPE_D_ECHANGE)
    public VueFilOuvert archiver(ContexteAutorisation contexte, String filVise) {
        Lecteur lecteur = acces.exigerUnePersonneDeLEtablissement(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        fil.archiver(lecteur.compte(), maintenant());
        sources.depots().echanges().archiver(fil, lecteur.compte());
        return new VueFilOuvert(fil.identifiant().toString(), false);
    }

    /** Le fil à deux avec ce collègue : celui qui existe, sinon un nouveau. Jamais deux actifs entre les mêmes. */
    @Journalise(ActeJournalise.OUVRIR_UN_FIL_A_DEUX)
    public VueFilOuvert ouvrirADeux(ContexteAutorisation contexte, String autre) {
        Lecteur lecteur = acces.exigerUnePersonneDeLEtablissement(contexte);
        String collegue = acces.exigerUnCollegue(contexte, autre);
        if (collegue.equals(lecteur.compte())) {
            throw new RegleMetierViolee("refus.application.communication.echanges.fil-a-deux-avec-soi",
                    "Un fil à deux s'ouvre avec une autre personne que vous.");
        }
        Instant maintenant = maintenant();
        Optional<Fil> existant = Fil.filADeux(sources.depots().echanges().filsDe(contexte, lecteur.compte()),
                lecteur.compte(), collegue, maintenant);
        if (existant.isPresent()) {
            return new VueFilOuvert(existant.get().identifiant().toString(), false);
        }
        Fil fil = Fil.aDeux(new Fil.Creation(contexte.etablissement(), lecteur.compte(), maintenant,
                sources.temps().identifiants()), collegue);
        sources.depots().echanges().creer(fil);
        return new VueFilOuvert(fil.identifiant().toString(), true);
    }

    private static RoleDansLeFil role(String code) {
        try {
            return code == null || code.isBlank() ? RoleDansLeFil.MEMBRE : RoleDansLeFil.valueOf(code.strip());
        } catch (IllegalArgumentException inconnu) {
            throw new RegleMetierViolee("refus.application.communication.echanges.role-inconnu",
                    "Rôle inconnu : {{role}}. Un groupe compte des membres et des modérateurs.",
                    ParametreDeRefus.texte("role", code));
        }
    }

    private Instant maintenant() {
        return sources.temps().horloge().instant();
    }
}
