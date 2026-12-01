package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Devis 16.19 (ADR-0036) — le gel (« legal hold ») : posé sur un usager ou une catégorie, avec motif
 * et autorité, il suspend toute épuration de ce qu'il vise jusqu'à sa levée, motivée elle aussi.
 * Chaque geste est journalisé; rien ne s'efface de l'histoire d'un gel.
 */
public class GererLesGelsDeConservation {

    static final String GERER = "conservation.gels.gerer";

    private final PortesDeLaConservation portes;

    public GererLesGelsDeConservation(PortesDeLaConservation portes) {
        this.portes = portes;
    }

    /** Ce qui motive la pose ou la levée d'un gel. */
    public record Motifs(String motif, String autorite) {
    }

    public record VueActe(String motif, String autorite, String par, Instant a) {

        static VueActe de(ActeDeGel acte) {
            return new VueActe(acte.motif(), acte.autorite(), acte.par(), acte.a());
        }
    }

    /** {@code portee} : USAGER ou CATEGORIE; {@code levee} absente tant que le gel est actif. */
    public record VueGel(UUID identifiant, String portee, UUID usager, UUID categorie, String categorieLibelle,
                         boolean actif, String motif, String autorite, String posePar, Instant poseA, VueActe levee) {
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CONSERVATION)
    public List<VueGel> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission(GererLeCalendrierDeConservation.CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        Map<IdentifiantValeur, String> libelles = portes.categories().de(etablissement).stream()
                .collect(Collectors.toMap(CategorieDeConservation::id, CategorieDeConservation::libelle));
        return portes.gels().de(etablissement).stream().map(gel -> new VueGel(gel.identifiant(),
                gel.usager().isPresent() ? "USAGER" : "CATEGORIE", gel.usager().orElse(null),
                gel.categorie().map(IdentifiantValeur::valeur).orElse(null),
                gel.categorie().map(libelles::get).orElse(null), gel.estActif(), gel.pose().motif(),
                gel.pose().autorite(), gel.pose().par(), gel.pose().a(),
                gel.levee().map(VueActe::de).orElse(null))).toList();
    }

    @Journalise(ActeJournalise.POSER_UN_GEL)
    public UUID gelerLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, Motifs motifs) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        ActeDeGel pose = acte(contexte, motifs);
        if (!portes.faits().usagerPresent(etablissement, usager.valeur())) {
            throw new RessourceIntrouvable("refus.application.conservation.aucun-usager-etablissement",
                    "Aucun usager « {{usager}} » dans cet établissement.",
                    ParametreDeRefus.texte("usager", String.valueOf(usager)));
        }
        GelDeConservation gel = GelDeConservation.surLUsager(portes.horodatage().nouvelIdentifiant(), etablissement,
                usager.valeur(), pose);
        portes.gels().poser(gel);
        return gel.identifiant();
    }

    @Journalise(ActeJournalise.POSER_UN_GEL)
    public UUID gelerLaCategorie(ContexteAutorisation contexte, UUID categorie, Motifs motifs) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        ActeDeGel pose = acte(contexte, motifs);
        CategorieDeConservation visee = portes.categorie(etablissement, categorie);
        GelDeConservation gel = GelDeConservation.surLaCategorie(portes.horodatage().nouvelIdentifiant(),
                etablissement, visee.id(), pose);
        portes.gels().poser(gel);
        return gel.identifiant();
    }

    @Journalise(ActeJournalise.LEVER_UN_GEL)
    public void lever(ContexteAutorisation contexte, UUID identifiant, Motifs motifs) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_ADMINISTRATION);
        ActeDeGel levee = acte(contexte, motifs);
        GelDeConservation gel = portes.gels().gel(contexte.etablissement(), identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.conservation.aucun-gel-etablissement",
                        "Aucun gel « {{identifiant}} » dans cet établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        portes.gels().lever(gel.lever(levee));
    }

    private ActeDeGel acte(ContexteAutorisation contexte, Motifs motifs) {
        return new ActeDeGel(motifs == null ? null : motifs.motif(), motifs == null ? null : motifs.autorite(),
                contexte.identifiantUtilisateur(), portes.horodatage().maintenant());
    }
}
