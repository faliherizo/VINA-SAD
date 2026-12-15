package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.FonctionnaliteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.SectionVhp;
import java.util.List;

/**
 * La forme JSON du manifeste, telle que la lit {@code plateforme-api} ({@code ManifesteDto} du contrat). Télésoin ne
 * déclare ni paramètre ni référentiel à VHP : il administre les siens (ADR-0271).
 */
record ManifesteVhpJson(String code, String cleNom, String version, List<Fonctionnalite> fonctionnalites,
                        List<String> permissions, List<Section> sections, List<Object> parametres,
                        List<Object> referentiels) {

    record Fonctionnalite(String code, String cleNom, boolean perimetreCertifie, boolean activeParDefaut) {

        static Fonctionnalite de(FonctionnaliteVhp fonctionnalite) {
            return new Fonctionnalite(fonctionnalite.code(), fonctionnalite.cleNom(),
                    fonctionnalite.perimetreCertifie(), fonctionnalite.activeParDefaut());
        }
    }

    /** @param fonctionnalite {@code null} pour un écran du socle : le contrat l'écrit ainsi */
    record Section(String code, String cleLibelle, String chemin, String permission, String fonctionnalite) {

        static Section de(SectionVhp section) {
            return new Section(section.code(), section.cleLibelle(), section.chemin(), section.permission(),
                    section.fonctionnalite().orElse(null));
        }
    }

    static ManifesteVhpJson de(ManifesteVhp manifeste) {
        ManifesteVhp.Identite identite = manifeste.identite();
        return new ManifesteVhpJson(identite.code(), identite.cleNom(), identite.version(),
                manifeste.fonctionnalites().stream().map(Fonctionnalite::de).toList(),
                List.copyOf(manifeste.permissions()), manifeste.sections().stream().map(Section::de).toList(),
                List.of(), List.of());
    }
}
