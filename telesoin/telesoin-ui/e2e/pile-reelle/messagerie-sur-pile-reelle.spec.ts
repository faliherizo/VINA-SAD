import { entetesDEcriture, ouvrirUneSessionApi } from './connexion-reelle';
import { expect, test } from '@playwright/test';

/**
 * Ma messagerie, sur la pile complète.
 *
 * <p>Ce qui s'éprouve ici ne peut pas l'être ailleurs : le filtrage par titre vit dans le cas
 * d'utilisation (AD-37), et sa contrepartie — la requête d'agrégation qui compte les non-lus — vit
 * dans PostgreSQL. Les essais unitaires couvrent le premier avec un dépôt qui ne filtre rien ; il
 * restait à vérifier que les deux, mis bout à bout, disent la même chose que la règle.
 *
 * <p>Le compte est <strong>relatif au lecteur</strong> : c'est la propriété la plus facile à perdre
 * en optimisant la requête, et la plus visible quand elle est perdue — une pastille apparaîtrait sur
 * l'écran de qui vient d'écrire, pour son propre message.
 */

/*
 * En série : ces essais écrivent tous dans le même fil, celui de madame Tremblay.
 *
 * Exécutés de front, l'aperçu que l'un vérifie est celui qu'un autre vient de remplacer — et
 * l'échec accuse alors la troncature, qui n'y est pour rien.
 */
test.describe.configure({ mode: 'serial' });

const BASE = 'http://localhost:4200';
const USAGERE = '11111111-1111-4111-8111-111111111111';

interface Resume {
    readonly messagesNonLus: number;
    readonly conversationsAvecDuNonLu: number;
    readonly conversations: readonly {
        readonly usager: string;
        readonly nomAffichage: string;
        readonly messagesNonLus: number;
        readonly apercu?: string;
    }[];
}

async function maMessagerie(compte: Parameters<typeof ouvrirUneSessionApi>[0]) {
    const session = await ouvrirUneSessionApi(compte);
    const reponse = await fetch(`${BASE}/api/communication/mes-conversations`, {
        headers: { Cookie: session.cookie },
    });
    return { statut: reponse.status, corps: reponse.ok ? ((await reponse.json()) as Resume) : null };
}

test('le magasinier n’a pas de messagerie, et le serveur le dit', async () => {
    // Un profil sans correspondance reçoit un refus, non une liste vide : une messagerie vide
    // poserait la question de savoir pourquoi elle l'est.
    const { statut } = await maMessagerie('magasinier');

    expect(statut, 'la gestion du parc n’ouvre pas de messagerie').toBe(403);
});

test('l’intervenante et l’usagère voient le même fil, avec des comptes différents', async () => {
    /*
     * Le compte de l'intervenante est relevé *avant* l'envoi, et comparé après.
     *
     * L'affirmer nul serait plus simple et faux : d'autres personnes lui écrivent — le film de
     * démonstration, par exemple, fait répondre l'usagère. Ce qu'on vérifie n'est pas qu'elle n'a
     * rien à lire, c'est que <strong>son propre message ne se compte pas contre elle</strong>.
     */
    const avant = await maMessagerie('intervenante');
    const nonLusAvant =
      avant.corps?.conversations.find((fil) => fil.usager === USAGERE)?.messagesNonLus ?? 0;

    const session = await ouvrirUneSessionApi('intervenante');
    const contenu = `Message de vérification (${new Date().toISOString()})`;
    const envoi = await fetch(`${BASE}/api/communication/usagers/${USAGERE}/messages`, {
        method: 'POST',
        headers: entetesDEcriture(session),
        body: JSON.stringify({ contenu }),
    });
    expect(envoi.status, 'l’équipe doit pouvoir écrire').toBe(201);

    const equipe = await maMessagerie('intervenante');
    const usagere = await maMessagerie('usagere');

    expect(equipe.statut).toBe(200);
    expect(usagere.statut).toBe(200);

    const filDeLEquipe = equipe.corps?.conversations.find((fil) => fil.usager === USAGERE);
    const filDeLUsagere = usagere.corps?.conversations.find((fil) => fil.usager === USAGERE);

    expect(filDeLEquipe, 'le fil figure dans la messagerie de l’équipe').toBeDefined();
    expect(filDeLUsagere, 'et dans celle de l’usagère').toBeDefined();

    // L'aperçu est le même des deux côtés : c'est une conversation, non deux boîtes aux lettres.
    expect(filDeLEquipe?.apercu).toEqual(filDeLUsagere?.apercu);
    expect(filDeLEquipe?.apercu).toContain('Message de vérification');

    // Le compte, lui, diffère : l'usagère a un message de plus à lire, l'intervenante non.
    expect(usagere.corps!.messagesNonLus).toBeGreaterThan(0);
    expect(
      filDeLEquipe!.messagesNonLus,
      'écrire ne doit rien ajouter au non-lu de celui qui écrit',
    ).toBe(nonLusAvant);
});

test('l’usagère ne voit que son propre fil', async () => {
    const { corps } = await maMessagerie('usagere');

    expect(corps!.conversations.map((fil) => fil.usager)).toEqual([USAGERE]);
});

test('les fils portent un nom, jamais un identifiant technique', async () => {
    const { corps } = await maMessagerie('intervenante');

    expect(corps!.conversations.length).toBeGreaterThan(0);
    for (const fil of corps!.conversations) {
        expect(fil.nomAffichage).not.toMatch(/^[0-9a-f]{8}-/);
        expect(fil.nomAffichage.trim()).not.toHaveLength(0);
    }
});

test('l’aperçu tient sur une ligne, quelle que soit la longueur du message', async () => {
    const session = await ouvrirUneSessionApi('intervenante');
    await fetch(`${BASE}/api/communication/usagers/${USAGERE}/messages`, {
        method: 'POST',
        headers: entetesDEcriture(session),
        // Volontairement très long et pourvu de retours de ligne : les deux défauts que la
        // troncature doit corriger avant que le fil n'atteigne l'écran.
        body: JSON.stringify({
            contenu: `Bonjour madame Tremblay,\n\n${'votre saturation demeure basse. '.repeat(20)}`,
        }),
    });

    const { corps } = await maMessagerie('usagere');
    const apercu = corps!.conversations[0].apercu ?? '';

    expect(apercu).not.toContain('\n');
    expect(apercu.length).toBeLessThanOrEqual(121);
    expect(apercu).toMatch(/…$/);
});
