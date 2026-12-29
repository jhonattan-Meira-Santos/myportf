import type { TypedSchema } from 'vee-validate'
import type { z } from 'zod'

/** Liga um esquema do zod 4 ao vee-validate. O adaptador oficial só aceita o zod 3. */
export function esquema<T extends z.ZodObject>(definicao: T): TypedSchema<z.input<T> & Record<string, any>, z.output<T>> {
  return {
    __type: 'VVTypedSchema',
    async parse(valores) {
      const resultado = await definicao.safeParseAsync(valores)
      if (resultado.success)
        return { value: resultado.data, errors: [] }
      const porCampo = new Map<string, string[]>()
      for (const problema of resultado.error.issues) {
        const caminho = problema.path.join('.')
        porCampo.set(caminho, [...(porCampo.get(caminho) ?? []), problema.message])
      }
      return { errors: [...porCampo].map(([path, errors]) => ({ path, errors })) }
    },
  }
}
