import {
  closestCenter, DndContext, KeyboardSensor, PointerSensor, TouchSensor, useSensor, useSensors, type DragEndEvent,
} from '@dnd-kit/core'
import {
  arrayMove, SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import type { HTMLAttributes, ReactNode, Ref } from 'react'

/** What a sortable row needs: the drag handle's ref and listeners, and whether it is being dragged. */
export interface DragProps {
  handleRef: Ref<HTMLButtonElement>
  handleProps: HTMLAttributes<HTMLButtonElement>
  dragging: boolean
}

interface SortableListProps<T extends { id: string }> {
  items: T[]
  onMove: (itemId: string, afterItemId: string | null) => void
  renderItem: (item: T, drag: DragProps) => ReactNode
  /** Class of the <ul>, so each page keeps its own list layout. */
  className?: string
}

/**
 * Drag-and-drop reordering by handle (items on the list page, lists on the home page), with mouse, touch (long press, so scrolling still works) and keyboard.
 * The result is sent as "move X after Y" rather than a full order (doc/sync.md, "Reorder").
 */
export function SortableList<T extends { id: string }>({ items, onMove, renderItem, className }: SortableListProps<T>) {
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 5 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 200, tolerance: 8 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )

  function onDragEnd({ active, over }: DragEndEvent) {
    if (!over || active.id === over.id) return
    const ids = items.map((item) => item.id)
    const reordered = arrayMove(ids, ids.indexOf(String(active.id)), ids.indexOf(String(over.id)))
    const index = reordered.indexOf(String(active.id))
    onMove(String(active.id), index === 0 ? null : reordered[index - 1])
  }

  return (
    <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
      <SortableContext items={items.map((item) => item.id)} strategy={verticalListSortingStrategy}>
        <ul className={className}>
          {items.map((item) => <SortableRow key={item.id} item={item} renderItem={renderItem} />)}
        </ul>
      </SortableContext>
    </DndContext>
  )
}

function SortableRow<T extends { id: string }>({ item, renderItem }: { item: T; renderItem: SortableListProps<T>['renderItem'] }) {
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } =
    useSortable({ id: item.id })
  const style = { transform: CSS.Transform.toString(transform), transition }
  return (
    <li ref={setNodeRef} style={style}>
      {renderItem(item, { handleRef: setActivatorNodeRef, handleProps: { ...attributes, ...listeners }, dragging: isDragging })}
    </li>
  )
}
