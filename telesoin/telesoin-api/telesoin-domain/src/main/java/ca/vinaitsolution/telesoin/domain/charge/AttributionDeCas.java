package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Un usager confié à un intervenant, dans un rôle auprès de lui, à compter d'un jour (critère 5.10 du Devis,
 * ADR-0045). L'attribution ne se modifie pas : elle se termine, par une fin datée et motivée; changer
 * d'intervenant, c'est terminer l'une et en ajouter une autre. L'historique de la charge de cas est la suite
 * de ces attributions.
 *
 * <p>Les jours sont ceux du calendrier de l'établissement. Une attribution vaut du jour de son début, compris,
 * au jour de sa fin, exclu : terminée « le 15 », elle ne compte plus dans la charge du 15.
 */
public record AttributionDeCas(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                               String intervenant, RoleAupresDeLUsager role, LocalDate debut, Trace attribuee,
                               Optional<Fin> fin) {

    static final int INTERVENANT_MAXIMAL = 128;
    static final int MOTIF_MAXIMAL = 500;

    /** La fin d'une attribution : le jour à compter duquel elle ne vaut plus, son motif, son auteur. */
    public record Fin(LocalDate le, String motif, Trace terminee) {

        public Fin {
            if (le == null || terminee == null) {
                throw new RegleMetierViolee("refus.domaine.charge.fin-attribution-dit-compter-quel-jour-qui",
                        "Une fin d'attribution dit à compter de quel jour, et qui l'a décidée.");
            }
            if (motif == null || motif.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.charge.dites-pourquoi-attribution-prend-fin",
                        "Dites pourquoi l'attribution prend fin.");
            }
            motif = motif.strip();
            if (motif.length() > MOTIF_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.charge.motif-tient-caracteres",
                        "Le motif tient en {{motifMaximal}} caractères.",
                        ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
            }
        }
    }

    public AttributionDeCas {
        if (identifiant == null || etablissement == null || usager == null || role == null || attribuee == null) {
            throw new RegleMetierViolee("refus.domaine.charge.attribution-nomme-usager-etablissement-role-auteur",
                    "Une attribution nomme son usager, son établissement, son rôle et son auteur.");
        }
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.charge.dites-quel-intervenant-usager-attribue",
                    "Dites à quel intervenant l'usager est attribué.");
        }
        intervenant = intervenant.strip();
        if (intervenant.length() > INTERVENANT_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.charge.identifiant-intervenant-tient-caracteres",
                    "L'identifiant de l'intervenant tient en {{intervenantMaximal}} caractères.",
                    ParametreDeRefus.texte("intervenantMaximal", String.valueOf(INTERVENANT_MAXIMAL)));
        }
        if (debut == null) {
            throw new RegleMetierViolee("refus.domaine.charge.dites-compter-quel-jour-usager-attribue",
                    "Dites à compter de quel jour l'usager est attribué.");
        }
        fin = fin == null ? Optional.empty() : fin;
    }

    /**
     * Attribue l'usager. Le premier jour peut être passé — une attribution décidée hier se consigne aujourd'hui —,
     * jamais à venir : une charge de cas ne compte pas ce qui n'a pas commencé.
     */
    public static AttributionDeCas attribuer(UUID identifiant, IdentifiantEtablissement etablissement,
                                             Attribution attribution, LocalDate aujourdHui) {
        if (attribution.debut() != null && attribution.debut().isAfter(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.charge.attribution-commence-plus-tard-aujourd-hui",
                    "Une attribution commence au plus tard aujourd'hui ({{aujourdHui}}).",
                    ParametreDeRefus.texte("aujourdHui", String.valueOf(aujourdHui)));
        }
        return new AttributionDeCas(identifiant, etablissement, attribution.usager(), attribution.intervenant(),
                attribution.role(), attribution.debut(), attribution.par(), Optional.empty());
    }

    /** Ce que décide celui qui attribue. */
    public record Attribution(IdentifiantUsager usager, String intervenant, RoleAupresDeLUsager role, LocalDate debut,
                              Trace par) {
    }

    /**
     * Refuse une attribution qui en recouvre une autre du même usager : le même intervenant ne l'a pas deux fois,
     * et un rôle exclusif n'a qu'un titulaire à la fois. Le recouvrement se juge du premier jour de la nouvelle
     * attribution : ce qui s'est terminé avant ne gêne pas.
     */
    public void exigerCompatibleAvec(Collection<AttributionDeCas> deLUsager) {
        for (AttributionDeCas autre : deLUsager) {
            if (!autre.usager().equals(usager) || !autre.valeEncoreLe(debut)) {
                continue;
            }
            if (autre.intervenant().equals(intervenant)) {
                throw new RegleMetierViolee("refus.domaine.charge.usager-deja-attribue-depuis-terminez-abord-attribution",
                        "Cet usager est déjà attribué à {{intervenant}} depuis le {{autre}} : terminez d'abord cette attribution.",
                        ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)),
                        ParametreDeRefus.texte("autre", String.valueOf(autre.debut())));
            }
            if (role.exclusif() && autre.role().valeur().equals(role.valeur())) {
                throw new RegleMetierViolee("refus.domaine.charge.role-titulaire-fois-tenu-depuis-terminez-abord",
                        "Ce rôle n'a qu'un titulaire à la fois : il est tenu par {{autre}} depuis le {{autre2}}. Terminez d'abord son attribution.",
                        ParametreDeRefus.texte("autre", String.valueOf(autre.intervenant())),
                        ParametreDeRefus.texte("autre2", String.valueOf(autre.debut())));
            }
        }
    }

    /** Termine l'attribution, au plus tôt le jour de son début et au plus tard aujourd'hui. */
    public AttributionDeCas terminer(Fin terminaison, LocalDate aujourdHui) {
        if (fin.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.charge.attribution-deja-pris-fin",
                    "Cette attribution a déjà pris fin le {{fin}}.",
                    ParametreDeRefus.texte("fin", String.valueOf(fin.get().le())));
        }
        if (terminaison.le().isBefore(debut) || terminaison.le().isAfter(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.charge.fin-tombe-entre-debut-attribution-aujourd-hui",
                    "La fin tombe entre le début de l'attribution ({{debut}}) et aujourd'hui ({{aujourdHui}}).",
                    ParametreDeRefus.texte("debut", String.valueOf(debut)),
                    ParametreDeRefus.texte("aujourdHui", String.valueOf(aujourdHui)));
        }
        return new AttributionDeCas(identifiant, etablissement, usager, intervenant, role, debut, attribuee,
                Optional.of(terminaison));
    }

    /** Vrai si l'attribution compte dans la charge de ce jour. */
    public boolean estActiveLe(LocalDate jour) {
        return !jour.isBefore(debut) && valeEncoreLe(jour);
    }

    /** Vrai si l'attribution n'a pas encore pris fin ce jour-là. */
    private boolean valeEncoreLe(LocalDate jour) {
        return fin.map(terminee -> terminee.le().isAfter(jour)).orElse(true);
    }
}
