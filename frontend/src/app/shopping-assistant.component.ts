import { CommonModule } from '@angular/common';
import { Component, EventEmitter, Output, Input, OnInit, AfterViewChecked, ViewChild, ElementRef, signal, effect } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { API_ROOT, NovaApiService } from './nova-api.service';
import { Product } from './product.model';
import { ProductImageComponent } from './product-image.component';

interface Thread { id: string; title: string; updatedAt: string }
interface ChatMessage {
  role: 'user' | 'assistant'; text: string; products: Product[];
  followups: string[]; confirmationId?: string; confirmed?: boolean;
}

@Component({
  selector: 'nova-shopping-assistant',
  standalone: true,
  imports: [CommonModule, FormsModule, ProductImageComponent],
  templateUrl: './shopping-assistant.component.html',
  styleUrl: './shopping-assistant.component.css'
})
export class ShoppingAssistantComponent implements OnInit, AfterViewChecked {
  @ViewChild('messageList') private messageList?: ElementRef<HTMLElement>;
  private followMessages = true;
  private renderedMessageState = '';
  @Input() dark = false;
  @Output() openProduct = new EventEmitter<Product>();
  @Output() signIn = new EventEmitter<void>();
  readonly enabled = signal(false);
  readonly open = signal(false);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly historyOpen = signal(false);
  readonly threads = signal<Thread[]>([]);
  readonly messages = signal<ChatMessage[]>([]);
  readonly current = signal('');
  draft = '';
  private generation = 0;

  constructor(readonly api: NovaApiService) {
    let owner: number | undefined;
    effect(() => {
      const id = this.api.session()?.user.id;
      if (id !== owner) {
        owner = id; this.generation++; this.current.set(''); this.messages.set([]);
        this.threads.set([]); this.historyOpen.set(false); this.error.set(''); this.draft = '';
      }
    });
  }
  trackScroll() {
    const el = this.messageList?.nativeElement;
    if (el) this.followMessages = el.scrollHeight - el.scrollTop - el.clientHeight < 48;
  }

  ngAfterViewChecked() {
    const el = this.messageList?.nativeElement;
    if (!el) return;
    const messages = this.messages();
    const last = messages[messages.length - 1];
    const state = messages.length + ':' + (last?.text.length ?? 0) + ':' + (last?.products.length ?? 0);
    if (state !== this.renderedMessageState) {
      this.renderedMessageState = state;
      if (this.followMessages) requestAnimationFrame(() => { if (el.isConnected) el.scrollTop = el.scrollHeight; });
    }
  }

  async ngOnInit() {
    try {
      const r = await fetch(API_ROOT + '/assistant/capabilities');
      if (r.ok) this.enabled.set((await r.json()).enabled === true);
    } catch { /* Assistant stays hidden when unavailable. */ }
  }

  private async request(path: string, method = 'GET', body?: unknown): Promise<Response> {
    const token = this.api.session()?.accessToken;
    if (!token) throw new Error('Please sign in to use the assistant.');
    const r = await fetch(API_ROOT + '/users/me/assistant/conversations' + path, {
      method, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body)
    });
    if (!r.ok) throw new Error(r.status === 429 ? 'Too many requests. Please try again later.'
      : r.status === 401 ? 'Please sign in again.' : 'The assistant could not complete this request.');
    return r;
  }

  async showHistory() {
    this.historyOpen.update(v => !v);
    if (!this.historyOpen()) return;
    const generation = this.generation;
    try {
      const threads = await (await this.request('')).json();
      if (generation === this.generation) this.threads.set(threads);
    } catch (e) { if (generation === this.generation) this.error.set(this.errorText(e)); }
  }

  newChat() {
    if (this.busy()) return;
    this.generation++;
    this.followMessages = true;
    this.current.set(''); this.messages.set([]); this.error.set(''); this.historyOpen.set(false); this.draft = '';
  }

  async loadThread(id: string) {
    if (this.busy()) return;
    const generation = ++this.generation;
    try {
      const data: Array<{role: 'user' | 'assistant'; content: string; products: Product[]}> =
        await (await this.request('/' + id)).json();
      if (generation !== this.generation) return;
      this.current.set(id);
      this.messages.set(data.map(m => ({role: m.role, text: m.content, products: m.products, followups: []})));
      this.historyOpen.set(false); this.error.set('');
    } catch (e) { this.error.set(this.errorText(e)); }
  }

  async send(value = this.draft) {
    const message = value.trim();
    if (!message || message.length > 1200 || this.busy()) return;
    if (!this.api.session()) { this.error.set('Please sign in to use the assistant.'); return; }
    const generation = this.generation;
    this.followMessages = true;
    this.busy.set(true); this.error.set(''); this.draft = ''; this.historyOpen.set(false);
    try {
      if (!this.current()) {
        const thread: Thread = await (await this.request('', 'POST', {})).json();
        if (generation !== this.generation) return;
        this.current.set(thread.id);
      }
      this.messages.update(m => [...m, {role:'user', text:message, products:[], followups:[]}]);
      const r = await this.request('/' + this.current() + '/messages', 'POST', {message});
      if (generation !== this.generation) return;
      if (!r.body) throw new Error('Streaming is unavailable in this browser.');
      this.messages.update(m => [...m, {role:'assistant', text:'', products:[], followups:[]}]);
      const reader = r.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';
      let done = false;
      while (!done) {
        const part = await reader.read();
        if (generation !== this.generation) { await reader.cancel(); return; }
        buffer += decoder.decode(part.value, {stream: !part.done});
        let boundary;
        while ((boundary = buffer.indexOf('\n\n')) >= 0) {
          const frame = buffer.slice(0, boundary); buffer = buffer.slice(boundary + 2);
          const type = frame.split('\n').find(l => l.startsWith('event: '))?.slice(7);
          const data = JSON.parse(frame.split('\n').find(l => l.startsWith('data: '))?.slice(6) || '{}');
          if (type === 'done') { done = true; break; }
          this.messages.update(items => {
            const copy = [...items]; const last = copy[copy.length - 1];
            if (!last || last.role !== 'assistant') return items;
            if (type === 'text') copy[copy.length - 1] = {...last, text:last.text + data.delta};
            if (type === 'metadata') copy[copy.length - 1] = {...last, products:data.products,
              followups:data.followups, confirmationId:data.confirmationId || undefined};
            return copy;
          });
        }
        if (part.done) { if (!done) throw new Error('Response interrupted. Please try again.'); break; }
      }
      await reader.cancel();
    } catch (e) { this.error.set(this.errorText(e)); }
    finally { this.busy.set(false); }
  }

  async confirm(index: number) {
    const item = this.messages()[index];
    if (!item?.confirmationId || item.confirmed || this.busy()) return;
    this.busy.set(true); this.error.set('');
    try {
      await this.request('/' + this.current() + '/confirmations/' + item.confirmationId, 'POST', {confirmed:true});
      this.messages.update(m => m.map((v,i) => i === index ? {...v, confirmed:true} : v));
      this.api.refreshCartFromServer();
    } catch (e) { this.error.set(this.errorText(e)); }
    finally { this.busy.set(false); }
  }

  private errorText(e: unknown) { return e instanceof Error ? e.message : 'Assistant unavailable.'; }
}
