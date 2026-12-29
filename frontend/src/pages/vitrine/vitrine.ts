import type { InjectionKey, Ref } from 'vue'
import type { Vitrine } from '@/lib/tipos'

/** Fornecido pelo LayoutVitrine, que só mostra as páginas depois de carregar. */
export const chaveVitrine: InjectionKey<Ref<Vitrine | null>> = Symbol('vitrine')
