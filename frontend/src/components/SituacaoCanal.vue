<script setup lang="ts">
import type { Publicacao, SituacaoPublicacao } from '@/lib/tipos'
import { Badge } from '@/components/ui/badge'

defineProps<{ publicacao: Publicacao }>()

const rotulos: Record<SituacaoPublicacao, string> = {
  AGUARDANDO: 'aguardando publicação',
  PENDENTE: 'sincronizando',
  PUBLICADO: 'publicado',
  ERRO: 'erro',
  RECONECTAR: 'reconecte a conta',
  DESVINCULADO: 'desvinculado',
}
</script>

<template>
  <Badge
    :variant="publicacao.situacao === 'PUBLICADO' ? 'secondary' : ['ERRO', 'RECONECTAR'].includes(publicacao.situacao) ? 'destructive' : 'outline'"
    :title="publicacao.erro ?? undefined"
  >
    {{ publicacao.canalRotulo }}: {{ rotulos[publicacao.situacao] }}
  </Badge>
</template>
